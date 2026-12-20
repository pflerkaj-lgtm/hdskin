package com.tvoynik.hdskin;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

import java.util.UUID;

public class SkinChunk implements IMessage {
    public UUID uuid = new UUID(0, 0);
    public int index, total;
    public byte[] data = new byte[0];

    public SkinChunk() {}

    public SkinChunk(UUID uuid, int index, int total, byte[] data) {
        this.uuid = uuid;
        this.index = index;
        this.total = total;
        this.data = data;
    }

    @Override
    public void fromBytes(ByteBuf b) {
        uuid = new UUID(b.readLong(), b.readLong());
        index = b.readInt();
        total = b.readInt();
        int len = b.readInt();
        if (len < 0 || len > HDSkinMod.CHUNK) len = 0;
        data = new byte[len];
        b.readBytes(data);
    }

    @Override
    public void toBytes(ByteBuf b) {
        b.writeLong(uuid.getMostSignificantBits());
        b.writeLong(uuid.getLeastSignificantBits());
        b.writeInt(index);
        b.writeInt(total);
        b.writeInt(data.length);
        b.writeBytes(data);
    }

    public static class ToClient extends SkinChunk {
        public ToClient() {}
        public ToClient(UUID u, int i, int t, byte[] d) { super(u, i, t, d); }
    }
}
