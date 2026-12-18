package com.ntnh.ntnhcore.modules.ntnh.antipenis;

import net.minecraft.world.ChunkPosition;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** A shape starts the flight. A second message without a shape ends it with a visual lightning strike. */
public class FlightMessage implements IMessage, IMessageHandler<FlightMessage, IMessage> {

    int target;
    Shape shape;
    int state;

    public FlightMessage() {}

    FlightMessage(int target, Shape shape, int state) {
        this.target = target;
        this.shape = shape;
        this.state = state;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(target);
        buf.writeBoolean(shape != null);
        if (shape == null) return;
        buf.writeInt(shape.base.chunkPosX);
        buf.writeInt(shape.base.chunkPosY);
        buf.writeInt(shape.base.chunkPosZ);
        buf.writeBoolean(shape.alongZ);
        buf.writeShort(state);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        target = buf.readInt();
        if (!buf.readBoolean()) return;
        shape = new Shape(new ChunkPosition(buf.readInt(), buf.readInt(), buf.readInt()), buf.readBoolean());
        state = buf.readUnsignedShort();
    }

    @Override
    public IMessage onMessage(FlightMessage message, MessageContext ctx) {
        FlightRenderer.receive(message);
        return null;
    }
}
