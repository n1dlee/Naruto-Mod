package com.sekwah.narutomod.network.s2c;

import com.sekwah.narutomod.client.renderer.KonanPaperRenderer;
import com.sekwah.narutomod.util.PaperTheatre;
import com.sekwah.narutomod.util.PaperTheatre.Beat;
import com.sekwah.narutomod.util.PaperTheatre.Lane;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record KonanPaperPacket(ResourceLocation dimension, int cast, long tick, Beat beat, Stage stage,
                               List<Lane> lanes, List<Vec3> tiles) {
    public record Stage(int subject, Vec3 center, Vec3 axis, float radius) {}

    public KonanPaperPacket {
        lanes = List.copyOf(lanes);
        tiles = List.copyOf(tiles);
        if (lanes.size() > PaperTheatre.MAX_LANES || tiles.size() > PaperTheatre.MAX_TILES) {
            throw new IllegalArgumentException("Paper effect exceeds its geometry budget");
        }
    }

    public static void encode(KonanPaperPacket packet, FriendlyByteBuf buf) {
        buf.writeResourceLocation(packet.dimension).writeVarInt(packet.cast);
        buf.writeLong(packet.tick);
        buf.writeEnum(packet.beat);
        buf.writeVarInt(packet.stage.subject()).writeFloat(packet.stage.radius());
        writePoint(buf, packet.stage.center());
        writePoint(buf, packet.stage.axis());
        buf.writeByte(packet.lanes.size());
        for (var lane : packet.lanes) {
            writePoint(buf, lane.start());
            writePoint(buf, lane.end());
            buf.writeByte(lane.delay());
        }
        buf.writeByte(packet.tiles.size());
        for (Vec3 cell : packet.tiles) {
            Vec3 offset = cell.subtract(packet.stage.center());
            buf.writeFloat((float) offset.x).writeFloat((float) offset.y).writeFloat((float) offset.z);
        }
    }

    public static KonanPaperPacket decode(FriendlyByteBuf buf) {
        var dimension = buf.readResourceLocation();
        int cast = buf.readVarInt();
        long tick = buf.readLong();
        Beat beat = buf.readEnum(Beat.class);
        int subject = buf.readVarInt();
        float radius = buf.readFloat();
        var stage = new Stage(subject, readPoint(buf), readPoint(buf), radius);
        int count = bounded(buf, PaperTheatre.MAX_LANES);
        var lanes = new ArrayList<Lane>(count);
        for (int i = 0; i < count; i++) lanes.add(new Lane(readPoint(buf), readPoint(buf), bounded(buf, 8)));
        int tileCount = bounded(buf, PaperTheatre.MAX_TILES);
        var tiles = new ArrayList<Vec3>(tileCount);
        for (int i = 0; i < tileCount; i++) tiles.add(stage.center().add(buf.readFloat(), buf.readFloat(), buf.readFloat()));
        return new KonanPaperPacket(dimension, cast, tick, beat, stage, lanes, tiles);
    }

    private static int bounded(FriendlyByteBuf buf, int limit) {
        int size = buf.readUnsignedByte();
        if (size > limit) throw new IllegalArgumentException("Invalid paper effect count: " + size);
        return size;
    }

    private static Vec3 readPoint(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    private static void writePoint(FriendlyByteBuf buf, Vec3 point) {
        buf.writeDouble(point.x).writeDouble(point.y).writeDouble(point.z);
    }

    public static void handle(KonanPaperPacket packet, Supplier<NetworkEvent.Context> context) {
        var ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> KonanPaperRenderer.receive(packet)));
        ctx.setPacketHandled(true);
    }
}
