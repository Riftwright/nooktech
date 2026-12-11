package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.datafixers.util.Either;

import dev.nooktech.TooltipLines;
import net.minecraft.ChatFormatting;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * A tooltip broken to the room right of the pointer (the user, 2026-11-26: 「クリエタブの説明が右に出たり左に出たりして
 * 目障り」): each line then fits there, so the game keeps it right of the pointer; Japanese between words, English at its
 * spaces, every character kept in its style; what fits, a picture, or too little room, left as it was. Measured as the
 * game's font measures most characters, a kana or ideograph 9 px, anything else 6.
 */
final class TooltipLinesTests {
    private TooltipLinesTests() {}

    static void register() {
        test("tooltip_lines_fit_the_room_right_of_the_pointer", 20, TooltipLinesTests::fit);
        test("tooltip_lines_keep_their_words_and_styles", 20, TooltipLinesTests::words);
        test("tooltip_lines_break_a_long_word_and_measure_bold", 20, TooltipLinesTests::longAndBold);
        test("tooltip_lines_japanese_broken_before_the_games_170_px", 20, TooltipLinesTests::beforeTheGame);
        test("tooltip_lines_of_a_slot_broken_to_the_room_before_the_game", 20, TooltipLinesTests::forRoom);
        test("tooltip_lines_an_items_name_stays_the_title", 20, TooltipLinesTests::forItem);
    }

    /** As the game's font: a kana or ideograph 9 px, anything else 6, a pixel more each in bold. */
    private static final TooltipLines.Measure MEASURE = (text, style) -> text.codePoints()
            .map(c -> (Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN || Character.UnicodeScript.of(c) == Character.UnicodeScript.HIRAGANA
                    || Character.UnicodeScript.of(c) == Character.UnicodeScript.KATAKANA ? 9 : 6) + (style.isBold() ? 1 : 0))
            .sum();

    private static int plain(String text) {
        return MEASURE.width(text, Style.EMPTY);
    }

    private static List<Either<FormattedText, TooltipComponent>> tooltip(Component... lines) {
        List<Either<FormattedText, TooltipComponent>> elements = new ArrayList<>();
        for (Component line : lines) {
            elements.add(Either.left(line));
        }
        return elements;
    }

    private static String text(Either<FormattedText, TooltipComponent> element) {
        return element.left().map(t -> t.getString(Integer.MAX_VALUE)).orElse("");
    }

    /**
     * A name and the Data Bank's warning on a screen 427 px wide, the pointer over the creative inventory's last column:
     * broken to the 134 px there, every line fits; at the first column, with room for it all, nothing changes; a picture is
     * left alone; with the pointer at the screen's edge it is left to the game.
     */
    static void fit(GameTestHelper helper) {
        int room = TooltipLines.room(427, 277);
        check(helper, room == 134, "room right of the pointer: 427 - 277 - 16 = 134, " + room);
        List<Either<FormattedText, TooltipComponent>> elements = tooltip(
                Component.literal("錆止めされた風化したスクラップベール"),
                Component.literal("電気のない時間が10時間になると、ボスも含めてデータがすべて消えます").withStyle(ChatFormatting.RED));
        check(helper, TooltipLines.fit(elements, room, MEASURE), "too wide for the room: broken");
        for (Either<FormattedText, TooltipComponent> element : elements) {
            check(helper, plain(text(element)) <= room, "every line fits the room: " + text(element));
        }
        check(helper, elements.size() >= 4, "both lines broken: " + elements.size());
        check(helper, !TooltipLines.fit(elements, room, MEASURE), "a second pass breaks nothing more");

        List<Either<FormattedText, TooltipComponent>> roomy = tooltip(Component.literal("データバンク"), Component.literal("Shiftで説明を表示"));
        check(helper, !TooltipLines.fit(roomy, TooltipLines.room(427, 133), MEASURE) && roomy.size() == 2, "room for it all: left as it was");

        TooltipComponent picture = new TooltipComponent() {};
        List<Either<FormattedText, TooltipComponent>> pictured = tooltip(Component.literal("Short-Range Magnet Chest, a long name indeed"));
        pictured.add(Either.right(picture));
        TooltipLines.fit(pictured, 100, MEASURE);
        check(helper, pictured.getLast().right().orElse(null) == picture, "a picture is kept, last as it was");

        List<Either<FormattedText, TooltipComponent>> edge = tooltip(Component.literal("電気のない時間が10時間になると、ボスも含めてデータがすべて消えます"));
        check(helper, !TooltipLines.fit(edge, TooltipLines.LEAST - 1, MEASURE) && edge.size() == 1, "too little room: left to the game");
        helper.succeed();
    }

    /**
     * Since 26.4 the game breaks an item's tooltip lines at 170 px, Japanese between any two characters: a line of ours
     * wider is broken there between words first, none starting with a closing bracket, each piece in its colour; the
     * lines around it kept as they were, and a line in English (the game breaks it at its spaces) left to the game.
     */
    static void beforeTheGame(GameTestHelper helper) {
        Component name = Component.literal("赤熱した鋼のインゴット");
        String hot = "まだ熱い：ブラインの大釜に浸けると焼き入れされる（あと30秒）";
        Component line = Component.literal(hot).withStyle(ChatFormatting.GOLD);
        Component english = Component.literal("Still hot: dip it in a brine cauldron to quench it (30 seconds left)");
        check(helper, TooltipLines.width(line, MEASURE) > TooltipLines.VANILLA_WIDTH && TooltipLines.width(english, MEASURE) > TooltipLines.VANILLA_WIDTH,
                "both wider than the game's 170 px");
        List<Component> broken = TooltipLines.breakForVanilla(List.of(name, line, english), MEASURE);
        check(helper, broken != null && broken.size() >= 4 && broken.getFirst() == name && broken.getLast() == english,
                "only the Japanese line broken: " + broken);
        StringBuilder joined = new StringBuilder();
        for (Component piece : broken.subList(1, broken.size() - 1)) {
            String text = piece.getString(Integer.MAX_VALUE);
            check(helper, TooltipLines.width(piece, MEASURE) <= TooltipLines.VANILLA_WIDTH, "fits 170 px: " + text);
            check(helper, !text.isEmpty() && "）、。".indexOf(text.charAt(0)) < 0, "no line starts with a closing mark: " + text);
            piece.visitUnbounded((style, part) -> {
                check(helper, part.isEmpty() || net.minecraft.network.chat.TextColor.fromLegacyFormat(ChatFormatting.GOLD).equals(style.getColor()),
                        "kept its colour: " + part);
                return Optional.empty();
            }, Style.EMPTY);
            joined.append(text);
        }
        check(helper, joined.toString().equals(hot), "read together, the line: " + joined);
        check(helper, TooltipLines.breakForVanilla(List.of(name, english), MEASURE) == null, "nothing of ours to break: left to the game");
        helper.succeed();
    }

    /**
     * Since 26.4 a slot's tooltip goes to the game as lines, with no GatherComponents asked: over the panel's last column
     * (134 px of room) each line of ours wider is broken to the room, English and Japanese alike, words and colours kept;
     * with the game's 170 px or more of room only the Japanese is broken, for the game; with less than LEAST, the same,
     * the tooltip left to the game (as Nookworks' TooltipRoom#forRoom: one rule for the two).
     */
    static void forRoom(GameTestHelper helper) {
        Component name = Component.literal("Magnet Chest");
        Component english = Component.literal("Still hot: dip it in a brine cauldron to quench it").withStyle(ChatFormatting.GOLD);
        Component japanese = Component.literal("電気のない時間が10時間になると、ボスも含めてデータがすべて消えます").withStyle(ChatFormatting.RED);
        int room = TooltipLines.room(427, 277);
        List<Component> broken = TooltipLines.forRoom(List.of(name, english, japanese), room, MEASURE);
        check(helper, broken != null && broken.getFirst() == name && broken.size() >= 5, "both long lines broken, the name kept: " + broken);
        StringBuilder joined = new StringBuilder();
        for (Component piece : broken.subList(1, broken.size())) {
            check(helper, TooltipLines.width(piece, MEASURE) <= room, "fits the room: " + piece.getString(Integer.MAX_VALUE));
            joined.append(piece.getString(Integer.MAX_VALUE)).append('|');
            piece.visitUnbounded((style, part) -> {
                check(helper, part.isEmpty() || style.getColor() != null, "kept its colour: " + part);
                return Optional.empty();
            }, Style.EMPTY);
        }
        check(helper, joined.toString().replace("|", " ").contains("dip it in a brine"), "English broken at its spaces: " + joined);
        List<Component> roomy = TooltipLines.forRoom(List.of(name, english, japanese), TooltipLines.VANILLA_WIDTH, MEASURE);
        List<Component> forGame = TooltipLines.breakForVanilla(List.of(name, english, japanese), MEASURE);
        check(helper, roomy != null && forGame != null && roomy.size() == forGame.size() && roomy.get(1) == english,
                "with the game's room, only the Japanese broken, for the game");
        check(helper, TooltipLines.forRoom(List.of(name, english), TooltipLines.LEAST - 1, MEASURE) == null, "too little room: left to the game");
        helper.succeed();
    }

    /**
     * An item's name broken to the room stays the tooltip's first line, its pieces joined by line breaks that the game's
     * own split keeps: since 26.4 the creative screen puts the tab's name second in the list and draws the first as the
     * title, and a name broken into list lines had the tab's name drawn between its pieces (Nookworks' V2, 2026-12-10).
     */
    static void forItem(GameTestHelper helper) {
        String japanese = "高精度分割トンネルと仕分けトンネルの組み合わせ";
        Component english = Component.literal("Still hot: dip it in a brine cauldron to quench it").withStyle(ChatFormatting.GOLD);
        int room = TooltipLines.room(427, 277);
        check(helper, plain(japanese) > room, "the name is wider than the room");
        List<Component> rest = TooltipLines.forRoom(List.of(english), room, MEASURE);
        List<Component> lines = TooltipLines.forItem(List.of(Component.literal(japanese), english), room, MEASURE);
        check(helper, lines != null && rest != null && lines.size() == 1 + rest.size(), "the name one line, the rest broken as forRoom: " + lines);
        String name = lines.getFirst().getString(Integer.MAX_VALUE);
        int pieces = name.split("\n", -1).length;
        check(helper, pieces >= 2 && name.replace("\n", "").equals(japanese), "the name's pieces joined by line breaks: " + name);
        for (String piece : name.split("\n", -1)) {
            check(helper, plain(piece) <= room, "each piece fits the room: " + piece);
        }
        // the game splits the title at its 170 px with the font's splitter, which breaks at a line break
        net.minecraft.client.StringSplitter splitter = new net.minecraft.client.StringSplitter((c, style) -> MEASURE.width(Character.toString(c), style));
        check(helper, splitter.splitLines(lines.getFirst(), TooltipLines.VANILLA_WIDTH, Style.EMPTY).size() == pieces,
                "the game's split breaks the name where it was joined, nowhere else");
        // the creative screen's tab line, put second, comes after the whole name
        List<Component> shown = new ArrayList<>(lines);
        shown.add(1, Component.literal("nookTechnology").withStyle(ChatFormatting.BLUE));
        check(helper, shown.getFirst().getString(Integer.MAX_VALUE).replace("\n", "").equals(japanese), "the tab's line after the name");

        Component shortName = Component.literal("Magnet Chest");
        List<Component> kept = TooltipLines.forItem(List.of(shortName, english), room, MEASURE);
        check(helper, kept != null && kept.getFirst() == shortName && kept.size() == 1 + rest.size(), "a short name left as it was");
        check(helper, TooltipLines.forItem(List.of(shortName), room, MEASURE) == null, "nothing to break: unchanged");
        check(helper, TooltipLines.forItem(List.of(), room, MEASURE) == null, "no lines: unchanged");
        helper.succeed();
    }

    /**
     * A word longer than the room - a Russian name, an F3+H id - broken where the line runs out, the pieces read together
     * the word, each fitting (r24 review, CX-08 / GM-10); a bold line measured bold: one that fits plain but not bold is
     * broken, and keeps its bold.
     */
    static void longAndBold(GameTestHelper helper) {
        String russian = "Коксовыталкиватель";
        List<Either<FormattedText, TooltipComponent>> name = tooltip(Component.literal(russian));
        check(helper, TooltipLines.fit(name, 70, MEASURE), "the long word broken");
        StringBuilder joined = new StringBuilder();
        for (Either<FormattedText, TooltipComponent> element : name) {
            check(helper, plain(text(element)) <= 70, "each piece fits 70 px: " + text(element));
            joined.append(text(element));
        }
        check(helper, joined.toString().equals(russian) && name.size() == 2, "read together, the word: " + joined + " in " + name.size());

        String id = "nooktech:precision_splitter_tunnel";
        List<FormattedText> idLines = TooltipLines.lines(Component.literal("Before " + id).withStyle(ChatFormatting.DARK_GRAY), 100, MEASURE);
        StringBuilder read = new StringBuilder();
        for (FormattedText line : idLines) {
            check(helper, TooltipLines.width(line, MEASURE) <= 100, "fits 100 px: " + line.getString(Integer.MAX_VALUE));
            read.append(read.isEmpty() ? "" : "|").append(line.getString(Integer.MAX_VALUE));
        }
        check(helper, read.toString().startsWith("Before|nooktech:prec"), "the short word on its own line, the id broken after: " + read);

        Component bold = Component.literal("Twelve letters").withStyle(ChatFormatting.BOLD);
        check(helper, plain("Twelve letters") <= 84 && TooltipLines.width(bold, MEASURE) > 84, "fits plain, not bold");
        List<Either<FormattedText, TooltipComponent>> bolded = tooltip(bold);
        check(helper, TooltipLines.fit(bolded, 84, MEASURE) && bolded.size() == 2, "broken as bold: " + bolded.size());
        for (Either<FormattedText, TooltipComponent> element : bolded) {
            FormattedText line = element.left().orElseThrow();
            check(helper, TooltipLines.width(line, MEASURE) <= 84, "fits 84 px bold: " + line.getString(Integer.MAX_VALUE));
            line.visitUnbounded((style, piece) -> {
                check(helper, piece.isEmpty() || style.isBold(), "kept bold: " + piece);
                return Optional.empty();
            }, Style.EMPTY);
        }
        helper.succeed();
    }

    /**
     * Japanese is broken between words - never before 、 or a small kana, never in "10時間" - and English at its spaces;
     * read together the lines are the line as it was, its spaces where it was broken aside, each character in its colour.
     */
    static void words(GameTestHelper helper) {
        String japanese = "電気のない時間が10時間になると、ボスも含めてデータがすべて消えます";
        List<FormattedText> lines = TooltipLines.lines(Component.literal(japanese), 80, MEASURE);
        StringBuilder joined = new StringBuilder();
        for (FormattedText line : lines) {
            String piece = line.getString(Integer.MAX_VALUE);
            check(helper, plain(piece) <= 80, "fits 80 px: " + piece);
            check(helper, !piece.isEmpty() && "、。ーっゃゅょッャュョ".indexOf(piece.charAt(0)) < 0, "no line starts with a closing mark or small kana: " + piece);
            joined.append(piece);
        }
        check(helper, joined.toString().equals(japanese), "the Japanese read together is the line: " + joined);
        check(helper, joined.indexOf("10時間") >= 0 && lines.stream().noneMatch(l -> l.getString(Integer.MAX_VALUE).endsWith("10")), "10時間 kept together");

        String english = "Loses all its data, bosses too, after ten hours without power";
        List<FormattedText> english80 = TooltipLines.lines(Component.literal(english), 80, MEASURE);
        List<String> words = new ArrayList<>();
        for (FormattedText line : english80) {
            String piece = line.getString(Integer.MAX_VALUE);
            check(helper, plain(piece) <= 80, "fits 80 px: " + piece);
            check(helper, !piece.startsWith(" ") && !piece.endsWith(" "), "broken at a space, dropped: [" + piece + "]");
            words.add(piece);
        }
        check(helper, String.join(" ", words).equals(english), "the English read together is the line: " + String.join(" ", words));

        Component mixed = Component.literal("機械に入れると：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal("速さ ×2・電力 ×2.4").withStyle(ChatFormatting.GOLD));
        List<FormattedText> parts = TooltipLines.lines(mixed, 90, MEASURE);
        check(helper, parts.size() >= 2, "broken: " + parts.size());
        for (FormattedText line : parts) {
            line.visitUnbounded((style, piece) -> {
                for (char c : piece.toCharArray()) {
                    boolean head = "機械に入れると：".indexOf(c) >= 0;
                    ChatFormatting want = head ? ChatFormatting.GRAY : ChatFormatting.GOLD;
                    check(helper, c == ' ' || net.minecraft.network.chat.TextColor.fromLegacyFormat(want).equals(style.getColor()),
                            "'" + c + "' lost its colour: " + style.getColor());
                }
                return Optional.empty();
            }, Style.EMPTY);
        }
        helper.succeed();
    }
}
