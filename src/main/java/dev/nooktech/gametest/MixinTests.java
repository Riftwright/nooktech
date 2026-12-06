package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

import dev.nooktech.TecMixinPlugin;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;

/**
 * The add-on's hooks into Nookworks and the game all find their places (nooktech.mixins.json lets an injector that finds
 * none go by, so a Nookworks change could drop one without a word): every server mixin's target class loaded, and each
 * of its injectors called from that class's code at least once, as the config's plugin (dev.nooktech.TecMixinPlugin)
 * found them applied - among them the hooks no other test reaches by what they do (the ticking wrapper's, the machine
 * screens' and the press's screen's, the Electrolytic Cell's).
 */
final class MixinTests {
    /** The mixins only proven here, each of whose hooks must be among those found. */
    private static final List<String> NAMED = List.of("BoundTickingBlockEntityMixin", "MachineMenuMixin", "PrintingPressMenuMixin",
            "ElectrolyticCellMixin", "PlanterTillMixin");

    static void register() {
        test("mixins_every_server_hook_finds_its_place", MixinTests::everyHook);
    }

    @SuppressWarnings("unchecked")
    static void everyHook(GameTestHelper helper) {
        Supplier<Map<String, Object>> plugin = TecMixinPlugin.loaded();
        check(helper, plugin != null, "the add-on's mixin config made its plugin, which keeps a record of the hooks");
        Map<String, Set<String>> targets = (Map<String, Set<String>>) plugin.get().get("targets");
        check(helper, targets != null, "the plugin kept which mixins were asked about");
        // every server mixin the config names, by name: counted as "twenty or more", four could go unasked and unseen
        // (r2, Gemini I-10). Jade's only with Jade there.
        List<String> unasked = new ArrayList<>();
        try (var in = MixinTests.class.getResourceAsStream("/nooktech.mixins.json")) {
            check(helper, in != null, "the mixin config is in the mod");
            for (var name : com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("mixins")) {
                String mixin = "dev.nooktech.mixin." + name.getAsString();
                if (!targets.containsKey(mixin) && !(name.getAsString().startsWith("Jade") && !ModList.get().isLoaded("jade"))) {
                    unasked.add(name.getAsString());
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        check(helper, unasked.isEmpty(), "every server mixin of the config was asked about: not " + unasked);
        // each target loaded, so every mixin has been applied
        boolean jade = ModList.get().isLoaded("jade");
        List<String> skipped = new ArrayList<>();
        for (Map.Entry<String, Set<String>> mixin : targets.entrySet()) {
            for (String target : mixin.getValue()) {
                if (!jade && target.contains(".jade.")) {
                    skipped.add(mixin.getKey());
                    continue;
                }
                try {
                    Class.forName(target, false, MixinTests.class.getClassLoader());
                } catch (ClassNotFoundException | LinkageError e) {
                    throw helper.assertionException(net.minecraft.network.chat.Component.literal(
                            "the target " + target + " of " + mixin.getKey() + " does not load: " + e));
                }
            }
        }
        Map<String, Object> seen = plugin.get();
        Set<String> done = (Set<String>) seen.get("done");
        Map<String, Integer> applied = (Map<String, Integer>) seen.get("applied");
        Set<String> missing = new TreeSet<>();
        for (Map.Entry<String, Set<String>> mixin : targets.entrySet()) {
            if (skipped.contains(mixin.getKey())) {
                continue;
            }
            for (String target : mixin.getValue()) {
                if (!done.contains(mixin.getKey() + "@" + target)) {
                    missing.add(mixin.getKey() + " was never applied to " + target);
                }
            }
        }
        check(helper, missing.isEmpty(), "every mixin applied: " + missing);
        Set<String> placeless = new TreeSet<>();
        applied.forEach((hook, calls) -> {
            if (calls <= 0) {
                placeless.add(hook);
            }
        });
        check(helper, placeless.isEmpty(), "every injector finds its place: none for " + placeless);
        for (String name : NAMED) {
            long hooks = applied.entrySet().stream().filter(e -> e.getKey().startsWith("dev.nooktech.mixin." + name + "#")).count();
            check(helper, hooks > 0, name + "'s hooks are found applied: " + applied.keySet());
        }
        helper.succeed();
    }

    private MixinTests() {}
}
