package com.sekwah.narutomod.util;

import com.sekwah.narutomod.util.ChibakuFormation.Source;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

public final class ChibakuDebrisCodec {
    private ChibakuDebrisCodec() {}

    public static List<Source> read(CompoundTag data) {
        var packed = data.getList("Sources", Tag.TAG_COMPOUND);
        var points = new ArrayList<Source>();
        for (int i = 0; i < Math.min(ChibakuFormation.MAX_SOURCES, packed.size()); i++) {
            var row = packed.getCompound(i);
            points.add(new Source(BlockPos.of(row.getLong("P")), row.getInt("C"),
                    row.getInt("B"), row.getInt("T"), row.getBoolean("D")));
        }
        return List.copyOf(points);
    }

    public static CompoundTag write(List<Source> sources) {
        var packed = new ListTag();
        for (int i = 0; i < Math.min(ChibakuFormation.MAX_SOURCES, sources.size()); i++) {
            var source = sources.get(i);
            var row = new CompoundTag();
            row.putLong("P", source.origin().asLong());
            row.putInt("C", source.tint());
            row.putInt("B", source.blockState());
            row.putInt("T", source.liftTick());
            row.putBoolean("D", source.displaced());
            packed.add(row);
        }
        var data = new CompoundTag();
        data.put("Sources", packed);
        return data;
    }
}
