package dev.nooktech.bulkhead;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import dev.nooktech.registry.TecParticles;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;

/**
 * A strike on Plasma Bulkhead sends a ripple across it from where it struck ({@link BulkheadRipple}: its panels turning
 * pale one after another as the wave reaches each): a hand or a tool's blow, an arrow, a Wither's skull or the like, or a
 * blast beside it (on the place nearest it, wider); with a ring of the plasma taking it.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class BulkheadHits {
    /** How far a ripple spreads, in blocks: from a blow or a shot, and from a blast. */
    static final double STRUCK = 2.5;
    static final double BLAST = 4.0;
    /** How far from its owner's middle a projectile set down is looked at for the wall between them, in blocks. */
    static final double LOOSED = 16.0;

    private BulkheadHits() {}

    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile().level() instanceof ServerLevel level) || event.getRayTraceResult().getType() != HitResult.Type.BLOCK
                || !(event.getRayTraceResult() instanceof BlockHitResult hit) || !level.getBlockState(hit.getBlockPos()).is(TecBlocks.PLASMA_BULKHEAD.get())) {
            return;
        }
        ripple(level, hit.getBlockPos(), hit.getLocation(), hit.getDirection(), STRUCK);
    }

    /**
     * A blow on the wall - a hand's, a tool's - where the player's aim meets it. Where it lands is the packet's word only:
     * the game asks whether it is within reach after this event, so it is asked here before the block is looked at - a
     * place named far off had the server load its chunk, or make it (the review of 2026-12-14). Public for tests.
     */
    @SubscribeEvent
    public static void onBlow(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START
                || !(event.getLevel() instanceof ServerLevel level) || !event.getEntity().isWithinBlockInteractionRange(event.getPos(), 1.0)
                || !level.isLoaded(event.getPos()) || !level.getBlockState(event.getPos()).is(TecBlocks.PLASMA_BULKHEAD.get())) {
            return;
        }
        var player = event.getEntity();
        Vec3 at = Vec3.atCenterOf(event.getPos());
        Direction side = event.getFace() != null ? event.getFace() : Direction.getApproximateNearest(player.getEyePosition().subtract(at));
        if (player.pick(player.blockInteractionRange() + 1.0, 1.0F, false) instanceof BlockHitResult aim && aim.getBlockPos().equals(event.getPos())) {
            at = aim.getLocation();
            side = aim.getDirection();
        }
        ripple(level, event.getPos(), at, side, STRUCK);
    }

    @SubscribeEvent
    static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Vec3 centre = event.getExplosion().center();
        int reach = (int) Math.ceil(event.getExplosion().radius()) + 1;
        BlockPos middle = BlockPos.containing(centre);
        BlockPos lo = middle.offset(-reach, -reach, -reach);
        BlockPos hi = middle.offset(reach, reach, reach);
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        // only the sections that may hold plasma are looked through: a blast anywhere else costs a few palette checks
        for (int cx = SectionPos.blockToSectionCoord(lo.getX()); cx <= SectionPos.blockToSectionCoord(hi.getX()); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(lo.getZ()); cz <= SectionPos.blockToSectionCoord(hi.getZ()); cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (int cy = SectionPos.blockToSectionCoord(lo.getY()); cy <= SectionPos.blockToSectionCoord(hi.getY()); cy++) {
                    int index = chunk.getSectionIndexFromSectionY(cy);
                    if (index < 0 || index >= chunk.getSectionsCount()
                            || !chunk.getSection(index).maybeHas(state -> state.is(TecBlocks.PLASMA_BULKHEAD.get()))) {
                        continue;
                    }
                    BlockPos from = new BlockPos(Math.max(lo.getX(), cx << 4), Math.max(lo.getY(), cy << 4), Math.max(lo.getZ(), cz << 4));
                    BlockPos to = new BlockPos(Math.min(hi.getX(), (cx << 4) + 15), Math.min(hi.getY(), (cy << 4) + 15), Math.min(hi.getZ(), (cz << 4) + 15));
                    for (BlockPos at : BlockPos.betweenClosed(from, to)) {
                        if (!chunk.getBlockState(at).is(TecBlocks.PLASMA_BULKHEAD.get())) {
                            continue;
                        }
                        double d = Vec3.atCenterOf(at).distanceToSqr(centre);
                        if (d < best) {
                            best = d;
                            nearest = at.immutable();
                        }
                    }
                }
            }
        }
        if (nearest == null) {
            return;
        }
        Vec3 off = centre.subtract(Vec3.atCenterOf(nearest));
        ripple(level, nearest, centre, Direction.getApproximateNearest(off), BLAST);
    }

    /**
     * No creature breaks a block on the far side of the wall from it (2026-12-11, checking that it holds a Wither): a hurt
     * Wither breaks its own block and one each way beside it, up three, and pressed against a membrane through its cells'
     * middles its block is the wall's own cell - so the one beside it was the cell beyond the wall, and what stood against
     * the wall's outside went. A block is spared whenever a membrane, or a node's quarter of one, lies between the
     * creature's middle and the block's; what is on its own side it breaks as before. The same holds for any creature that
     * breaks blocks by its body (the dragon's, a ravager's in leaves).
     */
    @SubscribeEvent
    static void onCreatureBreak(LivingDestroyBlockEvent event) {
        Vec3 from = event.getEntity().getBoundingBox().getCenter();
        if (wallBetween(event.getEntity().level(), from, Vec3.atCenterOf(event.getPos()), event.getPos()) != null) {
            event.setCanceled(true);
        }
    }

    /**
     * Nothing a creature looses starts on the far side of the wall from it (2026-12-11, the same check): a Wither's side
     * heads stand 1.3 blocks out from its middle, so pressed against a membrane one stood beyond it and loosed its skulls
     * outside - its blue ones broke what stood against the wall's outside and cratered the ground round the box. A
     * projectile set down across the wall from its owner's middle is not let into the world: the wall takes it where the
     * line between them meets it, with a ripple, as it takes one that strikes it. A ghast's fireball, set four blocks before
     * the ghast, the same; one from further off than {@link #LOOSED} is left alone.
     */
    @SubscribeEvent
    static void onLoosed(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof Projectile shot) || !(event.getLevel() instanceof ServerLevel level)
                || !(shot.getOwner() instanceof Entity owner) || owner.level() != level) {
            return;
        }
        Vec3 from = owner.getBoundingBox().getCenter();
        if (from.distanceToSqr(shot.position()) > LOOSED * LOOSED) {
            return;
        }
        BlockHitResult wall = wallBetween(level, from, shot.position(), null);
        if (wall != null) {
            event.setCanceled(true);
            if (level.getBlockState(wall.getBlockPos()).is(TecBlocks.PLASMA_BULKHEAD.get())) {
                ripple(level, wall.getBlockPos(), wall.getLocation(), wall.getDirection(), STRUCK);
            }
        }
    }

    /**
     * Where the wall - a membrane, or a node's part of one - stands between {@code from} and {@code to}, nearest
     * {@code from}; null if it does not. The cell {@code skip} (a block being broken, itself) is not counted.
     */
    public static @Nullable BlockHitResult wallBetween(BlockGetter level, Vec3 from, Vec3 to, @Nullable BlockPos skip) {
        return BlockGetter.traverseBlocks(from, to, level, (getter, cell) -> {
            BlockState state = getter.getBlockState(cell);
            if (!cell.equals(skip) && (state.is(TecBlocks.PLASMA_BULKHEAD.get()) || state.is(TecBlocks.BULKHEAD_NODE.get()))) {
                return state.getCollisionShape(getter, cell).clip(from, to, cell);
            }
            return null;
        }, getter -> null);
    }

    /**
     * No piston takes a node or its wall: they push nothing out of their way, and a piston drawing back does not clear the
     * block at its head when that is one of them (as it would any block there, the way bedrock is broken).
     */
    @SubscribeEvent
    static void onPiston(PistonEvent.Pre event) {
        if (event.getPistonMoveType() == PistonEvent.PistonMoveType.RETRACT) {
            BlockState head = event.getLevel().getBlockState(event.getFaceOffsetPos());
            if (head.is(TecBlocks.BULKHEAD_NODE.get()) || head.is(TecBlocks.PLASMA_BULKHEAD.get())) {
                event.setCanceled(true);
            }
        }
    }

    /**
     * A ripple sent out from {@code at} across the membrane in {@code cell}, on the plane of it the strike from
     * {@code side} meets most squarely (of those it holds), as far as {@code reach} - one particle, which the client makes
     * the ripple's panels of ({@link BulkheadRipple#panels}): its place the strike's on the membrane's middle, its "speed"
     * the plane's normal {@code reach} long. Whether one was sent.
     */
    public static boolean ripple(ServerLevel level, BlockPos cell, Vec3 at, Direction side, double reach) {
        int mask = PlasmaBulkheadBlock.mask(level.getBlockState(cell));
        Direction.Axis plane = (mask & 0xF << side.getAxis().ordinal() * 4) != 0 ? side.getAxis() : null;
        for (Direction.Axis normal : Direction.Axis.values()) {
            if (plane == null && (mask & 0xF << normal.ordinal() * 4) != 0) {
                plane = normal;
            }
        }
        if (plane == null) {
            return false;
        }
        double[] point = new double[3];
        for (Direction.Axis axis : Direction.Axis.values()) {
            int c = cell.get(axis);
            point[axis.ordinal()] = axis == plane ? c + 0.5 : Math.clamp(at.get(axis), c, c + 1.0);
        }
        Vec3 normal = Vec3.atLowerCornerOf(Direction.fromAxisAndDirection(plane, Direction.AxisDirection.POSITIVE).getUnitVec3i()).scale(reach);
        level.sendParticles(TecParticles.BULKHEAD_RIPPLE.get(), point[0], point[1], point[2], 0, normal.x, normal.y, normal.z, 1.0);
        level.playSound(null, point[0], point[1], point[2], SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.9F, 1.6F);
        return true;
    }
}
