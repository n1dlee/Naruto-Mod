package com.sekwah.narutomod.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.suggestion.Suggestion;
import com.sekwah.narutomod.entity.MangekyoBossVariant;
import net.minecraft.commands.CommandSourceStack;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BossSummonCommandTest {
    @Test
    void everyBossHasAResolvableNameInTheSuggestions() {
        var seen = EnumSet.noneOf(MangekyoBossVariant.class);
        for (String name : BossSummonCommand.names()) {
            var boss = BossSummonCommand.resolve(name);
            assertNotNull(boss, name);
            seen.add(boss);
        }
        assertEquals(EnumSet.allOf(MangekyoBossVariant.class), seen);
        assertNull(BossSummonCommand.resolve("27"));
        assertNull(BossSummonCommand.resolve("made_up_boss"));
    }

    @Test
    void painAliasesKeepTheExistingVariantAndCompoundNamesWork() {
        for (String name : List.of("pain", "YAHIKO", "nagato", "Deva Path", "Пейн")) {
            assertSame(MangekyoBossVariant.NAGATO, BossSummonCommand.resolve(name));
        }
        assertSame(MangekyoBossVariant.KONAN, BossSummonCommand.resolve("Конан"));
        assertSame(MangekyoBossVariant.MIGHT_GUY, BossSummonCommand.resolve("Might Guy"));
        assertSame(MangekyoBossVariant.WHITE_ZETSU, BossSummonCommand.resolve("white-zetsu"));
        assertSame(MangekyoBossVariant.NAGATO, MangekyoBossVariant.byId((byte) 11));
        assertSame(MangekyoBossVariant.KONAN, MangekyoBossVariant.byId((byte) 27));
    }

    @Test
    void brigadierSuggestsNamesAndAcceptsOptionalRelativeCoordinates() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(BossSummonCommand.create());
        var prefix = dispatcher.parse("summon ko", null);
        var suggestions = dispatcher.getCompletionSuggestions(prefix).join();
        assertEquals(List.of("konan"), suggestions.getList().stream().map(Suggestion::getText).toList());
        var named = dispatcher.parse("summon \"Might Guy\" ~ ~ ~6", null);
        assertFalse(named.getReader().canRead());
        assertNotNull(named.getContext().getCommand());
    }
}
