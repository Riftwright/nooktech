package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.Upgrades;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The r25 check of 2026-11-28 (Nookworks' r25 review, what a player meets beside vanilla, checked on the add-on; the
 * user: 「すべておすすめで直していいです」): the Heavy Hammer and the add-on's buckets in the tags vanilla and other mods
 * read, and a figure's fraction written as each language writes one.
 */
final class TextFixTests {
    private TextFixTests() {}

    static void register() {
        test("textfix_the_heavy_hammer_is_a_pickaxe_to_clusters_pots_and_other_mods", TextFixTests::hammerTags);
        test("textfix_the_add_on_s_buckets_are_in_c_buckets", TextFixTests::bucketTags);
        test("textfix_a_fraction_is_written_in_the_reader_s_language", TextFixTests::decimals);
        test("textfix_thousands_are_marked_as_the_reader_s_language_marks_them", TextFixTests::thousands);
    }

    private static TagKey<Item> tag(String id) {
        return TagKey.create(Registries.ITEM, Identifier.parse(id));
    }

    /**
     * As Nookworks' hammers: an amethyst cluster gives four shards and takes Fortune (cluster_max_harvestables), a
     * decorated pot shatters (breaks_decorated_pots), and other mods read it as a mining tool.
     */
    static void hammerTags(GameTestHelper helper) {
        ItemStack hammer = new ItemStack(TecItems.HEAVY_HAMMER.get());
        check(helper, hammer.is(ItemTags.CLUSTER_MAX_HARVESTABLES), "the Heavy Hammer should harvest amethyst clusters whole");
        check(helper, hammer.is(ItemTags.BREAKS_DECORATED_POTS), "the Heavy Hammer should shatter decorated pots");
        check(helper, hammer.is(tag("c:tools/mining_tool")), "the Heavy Hammer should be in #c:tools/mining_tool");
        helper.succeed();
    }

    /** NeoForge's #c:buckets names only its own sub-tags: the add-on's buckets are in it themselves, each in its own too. */
    static void bucketTags(GameTestHelper helper) {
        String[][] buckets = {{"coal_tar_bucket", "coal_tar"}, {"creosote_oil_bucket", "creosote"}, {"benzene_bucket", "benzene"}};
        for (String[] bucket : buckets) {
            Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse("nooktech:" + bucket[0]));
            ItemStack stack = new ItemStack(item);
            check(helper, stack.is(tag("c:buckets")), bucket[0] + " should be in #c:buckets");
            check(helper, stack.is(tag("c:buckets/" + bucket[1])), bucket[0] + " should be in #c:buckets/" + bucket[1]);
        }
        helper.succeed();
    }

    /**
     * A fraction is the key nooktech.decimal (its whole part, then its fraction: 0,5 in Spanish, Russian and Portuguese);
     * a whole figure stays a plain one; the short figures and the gear factors go through it.
     */
    static void decimals(GameTestHelper helper) {
        checkDecimal(helper, TecText.decimal(0.5, 1), "0", "5");
        checkDecimal(helper, TecText.decimal(1.25, 2), "1", "25");
        checkDecimal(helper, TecText.decimalFixed(10.0, 1), "10", "0");
        checkDecimal(helper, Upgrades.times(2.4), "2", "4");
        Component whole = TecText.decimal(2.0, 1);
        check(helper, !(whole.getContents() instanceof TranslatableContents) && whole.getString().equals("2"), "2.0 should read 2, not " + whole.getString());
        check(helper, Upgrades.times(16).getString().equals("16"), "x16 should read 16, not " + Upgrades.times(16).getString());
        // the server reads English: 10.4M as before, through the key
        check(helper, TecText.shortNumber(10_400_000).getString().equals("10.4M"), "10,400,000 should read 10.4M, not " + TecText.shortNumber(10_400_000).getString());
        boolean through = TecText.shortNumber(10_400_000).getSiblings().stream().anyMatch(c -> c.getContents() instanceof TranslatableContents t
                && t.getKey().equals("nooktech.decimal"));
        check(helper, through, "a short figure's fraction should go through nooktech.decimal");
        helper.succeed();
    }

    /**
     * A figure's thousands are joined by the key nooktech.thousands (the user, 2026-11-28, to marking them so in both
     * mods: 「おすすめ通りで」), so they read 4,000 in English and Japanese, 4.000 in Spanish and Portuguese, 4 000 in
     * Russian, as the JEI pages' own figures are written; beside a fraction (0,5 in Spanish) they never read as one.
     */
    static void thousands(GameTestHelper helper) {
        checkDecimal(helper, TecText.decimal(1234.5, 1), "1,234", "5");
        check(helper, TecText.number(999).getString().equals("999") && TecText.number(999).getSiblings().isEmpty(), "999 should be a plain 999");
        check(helper, TecText.number(4_000).getString().equals("4,000"), "4000 should read 4,000 on the server, not " + TecText.number(4_000).getString());
        check(helper, TecText.number(-1_234_567).getString().equals("-1,234,567"), "-1234567 should read -1,234,567, not " + TecText.number(-1_234_567).getString());
        long marks = TecText.number(1_234_567).getSiblings().stream().filter(c -> c.getContents() instanceof TranslatableContents t
                && t.getKey().equals("nooktech.thousands")).count();
        check(helper, marks == 2, "1,234,567 should have two marks through nooktech.thousands, not " + marks);
        net.minecraft.server.packs.resources.ResourceManager packs = new net.minecraft.server.packs.resources.MultiPackResourceManager(
                net.minecraft.server.packs.PackType.CLIENT_RESOURCES, helper.getLevel().getServer().getServerResources().resourceManager().listPacks().toList());
        java.util.Map<String, String[]> marked = java.util.Map.of("en_us", new String[] {",", "."}, "ja_jp", new String[] {",", "."},
                "es_es", new String[] {".", ","}, "pt_br", new String[] {".", ","}, "ru_ru", new String[] {" ", ","});
        marked.forEach((code, wanted) -> {
            com.google.gson.JsonObject table = ScreenTests.lang(packs, "nooktech", code);
            String mark = table == null || !table.has("nooktech.thousands") ? null : table.get("nooktech.thousands").getAsString();
            String point = table == null || !table.has("nooktech.decimal") ? null : table.get("nooktech.decimal").getAsString();
            check(helper, wanted[0].equals(mark), code + " should mark thousands with '" + wanted[0] + "', not '" + mark + "'");
            check(helper, ("%s" + wanted[1] + "%s").equals(point), code + " should write a fraction with '" + wanted[1] + "', not " + point);
        });
        helper.succeed();
    }

    private static String read(Object arg) {
        return arg instanceof Component c ? c.getString() : String.valueOf(arg);
    }

    private static void checkDecimal(GameTestHelper helper, Component written, String whole, String fraction) {
        boolean right = written.getContents() instanceof TranslatableContents t && t.getKey().equals("nooktech.decimal")
                && t.getArgs().length == 2 && read(t.getArgs()[0]).equals(whole) && read(t.getArgs()[1]).equals(fraction);
        check(helper, right, whole + "." + fraction + " should be nooktech.decimal(" + whole + ", " + fraction + "), not " + written);
    }
}
