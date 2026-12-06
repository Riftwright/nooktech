package dev.nooktech.kinetic;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * What the add-on keeps with a Nookworks Motor (an attachment: Nookworks keeps nothing of it): the way it is set to
 * turn - set to Auto, the way it settled on and what on - and what it turns now as last worked out, its sense and speed,
 * which the client draws its shaft by. Saved are the setting and what it settled on; the rest is worked out again each
 * tick ({@link Kinetics}). The client is sent its setting and its turning, not what it settled on, which only the
 * reckoning asks.
 */
public final class MotorDrive {
    /** How a Motor is set to turn, in its screen. */
    public enum Turn implements StringRepresentable {
        /**
         * The way what it drives wants, settled the first time it drives a belt's run or turns with other Motors: the run
         * the way it was laid, or the way those Motors already go - then kept ({@link #resolved}), so a Reversing Gear set in
         * its line afterwards sends the run back. Kept as long as what it settled on stands as it did: turned itself, or the
         * belt it drives the run at turned round, laid again another way or another belt, it settles anew (its tooltip
         * promises a belt the way it was laid, and turning the belt round is what a player tries first). Every Motor starts
         * so, so belts set up before turning had a way still carry as they did; set to Auto again in its screen, it settles
         * anew.
         */
        AUTO("auto"),
        /** Clockwise seen from its shaft's end. */
        FORWARD("forward"),
        /** Anticlockwise seen from its shaft's end. */
        REVERSE("reverse");

        public static final Codec<Turn> CODEC = StringRepresentable.fromEnum(Turn::values);
        private final String name;

        Turn(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }

        public Turn next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    /**
     * Saved: its setting, and set to Auto the way it settled on with what it settled on - its own facing then, and the belt
     * it drove the run at, where and laid which way. A save from before it kept what on has none of those: it takes the
     * belt it drives as what it settled on ({@link Motors#recheck}), so its runs carry on as they did.
     */
    public static final MapCodec<MotorDrive> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Turn.CODEC.optionalFieldOf("turn", Turn.AUTO).forGetter(d -> d.turn),
            Codec.INT.optionalFieldOf("resolved", 0).forGetter(d -> d.resolved),
            Direction.CODEC.optionalFieldOf("settled_facing").forGetter(d -> Optional.ofNullable(d.settledFacing)),
            BlockPos.CODEC.optionalFieldOf("settled_belt").forGetter(d -> Optional.ofNullable(d.settledBelt)),
            Direction.CODEC.optionalFieldOf("settled_belt_facing").forGetter(d -> Optional.ofNullable(d.settledBeltFacing)))
            .apply(i, (turn, resolved, facing, belt, beltFacing) -> {
                MotorDrive drive = new MotorDrive(turn);
                drive.resolved = Integer.signum(resolved);
                if (drive.resolved != 0) {
                    drive.settledFacing = facing.orElse(null);
                    drive.settledBelt = belt.orElse(null);
                    drive.settledBeltFacing = belt.isPresent() ? beltFacing.orElse(null) : null;
                }
                return drive;
            }));

    public static final StreamCodec<ByteBuf, MotorDrive> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, d -> d.turn.ordinal(),
            ByteBufCodecs.VAR_INT, d -> d.sense,
            ByteBufCodecs.VAR_INT, d -> d.speed,
            ByteBufCodecs.VAR_INT, d -> d.resolved,
            (turn, sense, speed, resolved) -> {
                MotorDrive drive = new MotorDrive(Turn.values()[Math.clamp(turn, 0, Turn.values().length - 1)]);
                drive.sense = sense;
                drive.speed = speed;
                drive.resolved = resolved;
                return drive;
            });

    private Turn turn;
    /** Set to Auto, the way it settled on (+1 forward, -1 reversed), or 0 for none yet. */
    int resolved;
    /** Settled, the way it faced then; null where it settled before it kept what on (a save from before). */
    @Nullable Direction settledFacing;
    /** Settled, the belt it drove the run at then; null where it settled turning with other Motors, no run. */
    @Nullable BlockPos settledBelt;
    /** That belt's facing then: the way it was laid. */
    @Nullable Direction settledBeltFacing;
    /** Its sense as last worked out: +1 forward, -1 reversed. */
    int sense = 1;
    /** Its speed as last worked out (its gear's, in half turns: kinetic.Spin). */
    int speed = Spin.BARE;
    /**
     * The half turn carried to its next turn of its machines at an odd speed ({@link Motors#turns}), the tick it last
     * turned them in and how many times it did: not saved (a half turn), nor sent.
     */
    private int halfCarried;
    private long turnedAt = Long.MIN_VALUE;
    private int turnedTimes;

    public MotorDrive() {
        this(Turn.AUTO);
    }

    public MotorDrive(Turn turn) {
        this.turn = turn;
    }

    public Turn turn() {
        return this.turn;
    }

    void setTurn(Turn turn) {
        this.turn = turn;
        this.unsettle();
    }

    /** Forgets the way it settled on, and what on: set to Auto, it settles anew. */
    void unsettle() {
        this.resolved = 0;
        this.settledFacing = null;
        this.settledBelt = null;
        this.settledBeltFacing = null;
    }

    /**
     * Keeps what it settled on: its own facing, and the belt it drives the run at ({@code belt} null for none) and that
     * belt's facing. Returns whether anything changed.
     */
    boolean settledOn(Direction facing, @Nullable BlockPos belt, @Nullable Direction beltFacing) {
        Direction laid = belt == null ? null : beltFacing;
        boolean changed = this.settledFacing != facing || !Objects.equals(this.settledBelt, belt)
                || this.settledBeltFacing != laid;
        this.settledFacing = facing;
        this.settledBelt = belt == null ? null : belt.immutable();
        this.settledBeltFacing = laid;
        return changed;
    }

    /** Set to Auto, the way it settled on: +1, -1, or 0 for none yet. */
    public int resolved() {
        return this.resolved;
    }

    public int sense() {
        return this.sense;
    }

    public int speed() {
        return this.speed;
    }

    /**
     * How many times it turns each machine it drives at its turn in {@code gameTime}, at {@code speed} half turns: what
     * it carried and {@code speed}, halved, the odd half carried on - counted once a tick, however many machines ask.
     */
    int turnsAt(int speed, long gameTime) {
        if (this.turnedAt != gameTime) {
            this.turnedAt = gameTime;
            int halves = this.halfCarried + speed;
            this.turnedTimes = halves / Spin.BARE;
            this.halfCarried = halves % Spin.BARE;
        }
        return this.turnedTimes;
    }

    /** Whether there is anything worth saving. */
    public boolean isDefault() {
        return this.turn == Turn.AUTO && this.resolved == 0;
    }
}
