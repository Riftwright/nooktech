package dev.nooktech.smithing;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.databank.BankUser;
import dev.nooktech.databank.Collected;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Powered Smithing Table (電動鍛冶台; the user, 2026-11-22: an automatic smithing table, one of the machines that use
 * what a Data Bank has collected): a smithing table on power, working the game's own smithing recipes - an armour trim,
 * the netherite upgrade, another mod's - one piece at a time. Its piece and its material go in from above or the sides,
 * what it makes out of the bottom, into the container below or dropped out under it.
 * <p>
 * Alone, its template stands in its own slot and one is used up with each piece, as at a smithing table. Beside a Data
 * Bank with power it may be set, on the bank's page of its screen, to a template the bank has learnt: that one is used
 * instead, and none is used up (DECISIONS: "each machine works alone with the item in a slot ... beside a Data Bank it
 * gains what the bank holds, nothing used up"). Set so with no bank that has it, it waits and says so - it never falls
 * back on its slot and spends a template unasked.
 * <p>
 * Forty ticks a piece at 20 FE/t; its hammer turns on a crank, so a speed gear makes it faster at the gears' power. It
 * counts as one of its bank's uses ({@link BankUser}).
 */
public class PoweredSmithingTableBlockEntity extends TecMachineBlockEntity implements BankUser {
    public static final int TEMPLATE = 0;
    public static final int BASE = 1;
    public static final int ADDITION = 2;
    public static final int OUTPUT = 3;
    public static final int GEAR = 4;
    public static final int FE_PER_TICK = 20;
    public static final int TICKS_PER_PIECE = 40;
    public static final int CAPACITY = 20_000;
    /** What it takes in a tick: enough for its top gear's draw (velarium's x32), with room to fill its store. */
    public static final int MAX_INSERT = FE_PER_TICK * 32 * 2;
    private static final int[] FROM_ABOVE_AND_SIDES = {BASE, ADDITION, TEMPLATE};
    private static final int[] FROM_BELOW = {OUTPUT};

    /** The bank's template it is set to use, by its item's id; null to use the one in its own slot. */
    private @Nullable Identifier chosen;
    /** How far through the piece being worked, in ungeared ticks (a piece is done at {@link #job}). */
    private double progress;
    private final OutputBuffer output = new OutputBuffer(this.items, OUTPUT, 1).heldWhile(this::holdsOutput);
    private final RecipeManager.CachedCheck<SmithingRecipeInput, SmithingRecipe> recipes = RecipeManager.createCheck(RecipeType.SMITHING);

    public PoweredSmithingTableBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.POWERED_SMITHING_TABLE.get(), pos, state, GEAR + 1, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.POWERED_SMITHING_TABLE;
    }

    @Override
    public void openScreen(Player player) {
        PoweredSmithingMenu.open(player, this);
    }

    public SpeedGear gear() {
        return SpeedGear.orNone(this.items.get(GEAR));
    }

    /** The bank beside it; null for none. */
    public @Nullable MobDataBankBlockEntity bank() {
        return this.level == null ? null : MobDataBankBlockEntity.besideUser(this.level, this.worldPosition);
    }

    @Override
    public boolean drawForBank(long cost) {
        return this.payBank(cost);
    }

    /** The bank's template it is set to use; null for its own slot's. */
    public @Nullable Item chosen() {
        return this.chosen == null ? null : BuiltInRegistries.ITEM.getOptional(this.chosen).orElse(null);
    }

    /** Sets it to use the bank's {@code template}, or with null its own slot's. The piece in work starts over. */
    public void choose(@Nullable Item template) {
        Identifier id = template == null ? null : BuiltInRegistries.ITEM.getKey(template);
        if (java.util.Objects.equals(id, this.chosen)) {
            return;
        }
        this.chosen = id;
        this.progress = 0;
        this.setChanged();
    }

    /** Whether it is set to a template of the bank's that no bank beside it, with power, has: it waits. */
    public boolean bankAway() {
        Item template = this.chosen();
        if (this.chosen == null) {
            return false;
        }
        MobDataBankBlockEntity bank = this.bank();
        return template == null || bank == null || !bank.powered() || !bank.has(Collected.Kind.TEMPLATES, template);
    }

    /** Whether only power keeps the bank's template from it: a bank beside it has it, short of power for a while. */
    private boolean bankShortOfPower() {
        Item template = this.chosen();
        MobDataBankBlockEntity bank = this.bank();
        return template != null && bank != null && !bank.powered() && bank.has(Collected.Kind.TEMPLATES, template);
    }

    /** The template it works with now: the bank's it is set to, if a bank has it; else its own slot's; empty for none. */
    public ItemStack template() {
        if (this.chosen != null) {
            Item template = this.chosen();
            return this.bankAway() || template == null ? ItemStack.EMPTY : new ItemStack(template);
        }
        return this.items.get(TEMPLATE);
    }

    /** A piece's work: forty ticks, the server's machine time on it. */
    public static int job() {
        return Math.max(1, MachineTuning.time(TICKS_PER_PIECE));
    }

    /** Power a working tick draws now. */
    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, TICKS_PER_PIECE) * this.gear().energy();
    }

    /** What it would make of what it holds, as it is set; empty for nothing (no recipe, or one that changes nothing). */
    public ItemStack made() {
        if (!(this.level instanceof ServerLevel server)) {
            return ItemStack.EMPTY;
        }
        ItemStack template = this.template();
        ItemStack base = this.items.get(BASE);
        // with no template the recipes are still asked, as vanilla's table asks them: another mod's smithing recipe may
        // want none (r2, Gemini I-09). Not while it is set to a bank's template it cannot reach: that is no empty slot
        if (base.isEmpty() || this.chosen != null && this.bankAway()) {
            return ItemStack.EMPTY;
        }
        SmithingRecipeInput input = new SmithingRecipeInput(template, base, this.items.get(ADDITION));
        Optional<RecipeHolder<SmithingRecipe>> recipe = this.recipes.getRecipeFor(input, server);
        return recipe.map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PoweredSmithingTableBlockEntity table) {
        ServerLevel server = (ServerLevel) level;
        table.output.flush(server, pos);
        ItemStack made = table.items.get(BASE).isEmpty() ? ItemStack.EMPTY : table.made();
        if (table.items.get(BASE).isEmpty()) {
            table.progress = 0;
            table.setStatus(table.tecIdleOrHeld(table.output));
        } else if (table.bankAway()) {
            if (!table.bankShortOfPower()) {
                table.progress = 0;
            } // else held, as the Enchanter holds its job: zeroed, a supply under the bank's draw never finished a piece
            table.setStatus(TecStatus.NO_BANK);
        } else if (made.isEmpty()) {
            table.progress = 0;
            table.setStatus(table.template().isEmpty() ? TecStatus.NO_TEMPLATE : TecStatus.NO_SMITHING);
        } else if (!table.output.fits(made)) {
            table.setStatus(table.tecOutputWaits());
        } else if (!table.redstoneAllows()) {
            table.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = table.energyPerTick();
            if (table.energyStored() < table.tickCost(exact)) {
                table.setStatus(TecStatus.NO_POWER);
            } else {
                table.payTick(exact);
                table.setStatus(TecStatus.RUNNING);
                table.work(server, pos);
                table.setChanged();
            }
        }
        table.showLamp(level, pos);
    }

    /**
     * A tick's work: its gear's speed in ungeared ticks, and every piece's worth done made - while there is a piece left,
     * its material and its template, and room for what it makes. A template of its own slot is used up with each piece;
     * the bank's is not.
     */
    private void work(ServerLevel level, BlockPos pos) {
        int job = job();
        this.progress += this.gear().speed();
        while (this.progress >= job) {
            ItemStack made = this.made();
            if (made.isEmpty() || !this.output.fits(made)) {
                break;
            }
            this.progress -= job;
            this.items.get(BASE).shrink(1);
            this.items.get(ADDITION).shrink(1);
            if (this.chosen == null) {
                this.items.get(TEMPLATE).shrink(1);
            } else if (this.bank() instanceof MobDataBankBlockEntity bank) { // the bank's template lent, none used up
                bank.lent(level, dev.nooktech.advancement.TecTriggers.SMITHING_FROM_BANK);
            }
            this.output.store(made);
        }
        this.progress = Math.min(this.progress, job);
        this.output.flush(level, pos);
    }

    /** Another item clicked in over what is being worked starts the job over. */
    @Override
    protected void swapped(int slot) {
        if (slot == BASE || slot == ADDITION || slot == TEMPLATE) {
            this.progress = 0;
        }
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    @Override
    public int guiProgress() {
        return (int) Math.min(this.progress, job());
    }

    @Override
    public int guiProgressMax() {
        return job();
    }

    /** Its status, the bank's template it is set to, and the gear fitted in it. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        Item template = this.chosen();
        if (template != null) {
            lines.accept(Component.translatable("gui.nooktech.jade.powered_smithing_table.bank", new ItemStack(template).getHoverName())
                    .withColor(TecText.QUIET));
        }
        ItemStack gear = this.items.get(GEAR);
        if (!gear.isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.jade.fitted", gear.getHoverName()).withColor(TecText.QUIET));
        }
    }

    /**
     * What slot {@code slot} takes, as the game's own smithing table's slots do - by the recipes' sets a client is sent
     * too, so the screen's stand-in asks the same.
     */
    public static boolean takes(int slot, ItemStack stack, @Nullable RecipeAccess recipes) {
        if (slot == GEAR) {
            return SpeedGear.of(stack) != null;
        }
        if (recipes == null || stack.isEmpty()) {
            return false;
        }
        return switch (slot) {
            case TEMPLATE -> recipes.propertySet(RecipePropertySet.SMITHING_TEMPLATE).test(stack);
            case BASE -> recipes.propertySet(RecipePropertySet.SMITHING_BASE).test(stack);
            case ADDITION -> recipes.propertySet(RecipePropertySet.SMITHING_ADDITION).test(stack);
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack, this.level == null ? null : this.level.recipeAccess());
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? FROM_BELOW : FROM_ABOVE_AND_SIDES;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot == OUTPUT;
    }

    /** Broken, it drops what it kept back for want of room, with its slots. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("progress", this.progress);
        if (this.chosen != null) {
            output.putString("bank_template", this.chosen.toString());
        }
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = Math.max(0, input.getDoubleOr("progress", 0));
        this.chosen = Identifier.tryParse(input.getStringOr("bank_template", ""));
        if (this.chosen != null && this.chosen.getPath().isEmpty()) {
            this.chosen = null;
        }
        this.output.load(input);
    }

    // ---------------------------------------------------------------- the patterns its templates lay

    private static @Nullable RecipeMap patternsFrom;
    private static Map<Item, Identifier> patterns = Map.of();

    /**
     * The armour trim pattern each smithing template lays, by the server's recipes: read once a load, and sent to a
     * client as the machine's screen opens - it has no smithing recipes, and so cannot tell which pattern a template is
     * for to draw it on an armour stand. A template with none here (the netherite upgrade) lays no trim.
     */
    public static synchronized Map<Item, Identifier> patterns(MinecraftServer server) {
        RecipeMap recipes = server.getRecipeManager().recipeMap();
        if (recipes != patternsFrom) {
            Map<Item, Identifier> found = new LinkedHashMap<>();
            ItemStack piece = new ItemStack(Items.IRON_CHESTPLATE);
            ItemStack material = new ItemStack(Items.IRON_INGOT);
            for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
                if (!(holder.value() instanceof SmithingTrimRecipe trim) || trim.templateIngredient().isEmpty()) {
                    continue;
                }
                trim.templateIngredient().get().items().forEach(template -> {
                    // the recipe keeps its pattern to itself: read off a piece it trims
                    ArmorTrim laid = trim.assemble(new SmithingRecipeInput(new ItemStack(template), piece, material)).get(DataComponents.TRIM);
                    if (laid != null) {
                        laid.pattern().unwrapKey().ifPresent(key -> found.putIfAbsent(template.value(), key.identifier()));
                    }
                });
            }
            patterns = Map.copyOf(found);
            patternsFrom = recipes;
        }
        return patterns;
    }
}
