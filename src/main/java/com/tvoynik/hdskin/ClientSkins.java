package com.tvoynik.hdskin;

import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ResourceLocation;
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
    private static boolean installTried = false;
    private static boolean installed = false;
    private static String installError = "";
    private static final Map<UUID, ResourceLocation> textures = new HashMap<>();
    private static final Map<UUID, List<byte[]>> incoming = new HashMap<>();

    public static void init() {
        key = new KeyBinding("Открыть HD скины", Keyboard.KEY_K, "HD Skin");
        ClientRegistry.registerKeyBinding(key);
        for (Field f : NetworkPlayerInfo.class.getDeclaredFields()) {
            if (Map.class.isAssignableFrom(f.getType())) {
                f.setAccessible(true);
                mapField = f;
                break;
            }
        }
        MinecraftForge.EVENT_BUS.register(new ClientSkins());
    }

    public static ResourceLocation get(UUID id) {
        return textures.get(id);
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

    public static void applyLocal(byte[] png) {
        UUID id = Minecraft.getMinecraft().player.getUniqueID();
        List<byte[]> l = new ArrayList<>();
        l.add(png);
        build(id, l);
    }

    public static String check() {
        Minecraft mc = Minecraft.getMinecraft();
        UUID id = mc.player.getUniqueID();
        if (textures.get(id) == null) return "Текстура не создана";
        if (!installTried) install();
        if (!installed) return "Не удалось перехватить рендер: " + installError;
        return "OK: скин применён, нажми F5";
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

    // подменяем отрисовщик игрока на свой (имена полей не нужны, ищем по типу)
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void install() {
        installTried = true;
        try {
            RenderManager rm = Minecraft.getMinecraft().getRenderManager();
            Map<String, RenderPlayer> skinMap = null;
            for (Field f : RenderManager.class.getDeclaredFields()) {
                if (!Map.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                Object o = f.get(rm);
                if (o instanceof Map && ((Map) o).get("default") instanceof RenderPlayer) {
                    skinMap = (Map<String, RenderPlayer>) o;
                    break;
                }
            }
            if (skinMap == null) {
                installError = "не найдена таблица рендера";
                return;
            }
            for (String k : new ArrayList<>(skinMap.keySet())) {
                RenderPlayer old = skinMap.get(k);
                if (old instanceof HDRender) continue;
                HDRender n = new HDRender(rm, "slim".equals(k));
                copyState(old, n);
                skinMap.put(k, n);
            }
            installed = true;
        } catch (Throwable t) {
            installError = String.valueOf(t);
            t.printStackTrace();
        }
    }

    // переносим модель и слои (броня, предметы, слои других модов) со старого отрисовщика
    private static void copyState(RenderPlayer from, RenderPlayer to) {
        try {
            for (Field f : RenderLivingBase.class.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                if (ModelBase.class.isAssignableFrom(f.getType())
                        || List.class.isAssignableFrom(f.getType())) {
                    f.set(to, f.get(from));
                }
            }
        } catch (Throwable t) {
            t.printStackTrace();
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
        if (!installTried) install();
        for (UUID id : new ArrayList<>(textures.keySet())) apply(id);
    }
}
