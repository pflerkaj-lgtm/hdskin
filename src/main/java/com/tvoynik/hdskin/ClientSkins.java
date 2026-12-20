package com.tvoynik.hdskin;

import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.util.*;

@SideOnly(Side.CLIENT)
public class ClientSkins {
    public static KeyBinding key;
    private static Field mapField;
    private static final Map<UUID, ResourceLocation> textures = new HashMap<>();
    private static final Map<UUID, List<byte[]>> incoming = new HashMap<>();

    public static void init() {
        key = new KeyBinding("Открыть HD скины", Keyboard.KEY_K, "HD Skin");
        ClientRegistry.registerKeyBinding(key);
        // ищем в NetworkPlayerInfo единственную таблицу с текстурами (по типу, без имён полей)
        for (Field f : NetworkPlayerInfo.class.getDeclaredFields()) {
            if (Map.class.isAssignableFrom(f.getType())) {
                f.setAccessible(true);
                mapField = f;
                break;
            }
        }
        MinecraftForge.EVENT_BUS.register(new ClientSkins());
    }

    public static void send(byte[] png) {
        UUID id = Minecraft.getMinecraft().player.getUniqueID();
        int total = (png.length + HDSkinMod.CHUNK - 1) / HDSkinMod.CHUNK;
        for (int i = 0; i < total; i++) {
            int from = i * HDSkinMod.CHUNK;
            int to = Math.min(png.length, from + HDSkinMod.CHUNK);
            HDSkinMod.NET.sendToServer(new SkinChunk(id, i, total, Arrays.copyOfRange(png, from, to)));
        }
    }

    public static void receive(SkinChunk m) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (m.index == 0) incoming.put(m.uuid, new ArrayList<>());
            List<byte[]> list = incoming.get(m.uuid);
            if (list == null || list.size() != m.index) return;
            list.add(m.data);
            if (list.size() == m.total) {
                incoming.remove(m.uuid);
                build(m.uuid, list);
            }
        });
    }

    private static void build(UUID id, List<byte[]> list) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (byte[] part : list) out.write(part);
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(out.toByteArray()));
            if (img == null) return;
            Minecraft mc = Minecraft.getMinecraft();
            ResourceLocation old = textures.get(id);
            if (old != null) mc.getTextureManager().deleteTexture(old);
            textures.put(id, mc.getTextureManager()
                    .getDynamicTextureLocation("hdskin", new DynamicTexture(img)));
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    @SuppressWarnings("unchecked")
    private static void apply(UUID id) {
        ResourceLocation loc = textures.get(id);
        Minecraft mc = Minecraft.getMinecraft();
        if (loc == null || mapField == null || mc.getConnection() == null) return;
        NetworkPlayerInfo info = mc.getConnection().getPlayerInfo(id);
        if (info == null) return;
        try {
            Map<MinecraftProfileTexture.Type, ResourceLocation> m =
                    (Map<MinecraftProfileTexture.Type, ResourceLocation>) mapField.get(info);
            if (m != null && m.get(MinecraftProfileTexture.Type.SKIN) != loc) {
                m.put(MinecraftProfileTexture.Type.SKIN, loc);
            }
        } catch (Exception ignored) {}
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent e) {
        if (key.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiHDSkin());
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        for (UUID id : new ArrayList<>(textures.keySet())) apply(id);
    }

    @SubscribeEvent
    public void onRender(RenderPlayerEvent.Pre e) {
        apply(e.getEntityPlayer().getUniqueID());
    }
}
