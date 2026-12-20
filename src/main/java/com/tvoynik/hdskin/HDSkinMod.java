package com.tvoynik.hdskin;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Mod(modid = HDSkinMod.MODID, name = "HD Skin", version = "1.0")
public class HDSkinMod {
    public static final String MODID = "hdskin";
    public static final int CHUNK = 20000;
    public static final int MAX_CHUNKS = 200;

    public static SimpleNetworkWrapper NET;

    private static final Map<UUID, List<byte[]>> skins = new ConcurrentHashMap<>();
    private static final Map<UUID, List<byte[]>> partial = new ConcurrentHashMap<>();

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        NET = NetworkRegistry.INSTANCE.newSimpleChannel(MODID);
        NET.registerMessage(ServerHandler.class, SkinChunk.class, 0, Side.SERVER);
        NET.registerMessage(ClientHandler.class, SkinChunk.ToClient.class, 1, Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(this);
        if (e.getSide() == Side.CLIENT) {
            ClientSkins.init();
        }
    }

    public static class ServerHandler implements IMessageHandler<SkinChunk, IMessage> {
        @Override
        public IMessage onMessage(SkinChunk m, MessageContext ctx) {
            EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> receive(p, m));
            return null;
        }
    }

    public static class ClientHandler implements IMessageHandler<SkinChunk.ToClient, IMessage> {
        @Override
        public IMessage onMessage(SkinChunk.ToClient m, MessageContext ctx) {
            ClientSkins.receive(m);
            return null;
        }
    }

    private static void receive(EntityPlayerMP p, SkinChunk m) {
        UUID id = p.getUniqueID();
        if (m.data.length > CHUNK || m.total < 1 || m.total > MAX_CHUNKS) return;
        if (m.index == 0) partial.put(id, new ArrayList<>());
        List<byte[]> list = partial.get(id);
        if (list == null || list.size() != m.index) return;
        list.add(m.data);
        if (list.size() == m.total) {
            partial.remove(id);
            skins.put(id, list);
            for (int i = 0; i < list.size(); i++) {
                NET.sendToAll(new SkinChunk.ToClient(id, i, list.size(), list.get(i)));
            }
        }
    }

    @SubscribeEvent
    public void onJoin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP target = (EntityPlayerMP) e.player;
        for (Map.Entry<UUID, List<byte[]>> en : skins.entrySet()) {
            List<byte[]> list = en.getValue();
            for (int i = 0; i < list.size(); i++) {
                NET.sendTo(new SkinChunk.ToClient(en.getKey(), i, list.size(), list.get(i)), target);
            }
        }
    }
}
