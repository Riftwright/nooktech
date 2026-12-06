package dev.nooktech.client;

import dev.nooktech.registry.TecSounds;
import dev.nooktech.zipline.ZiplineTrolley;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * A zipline trolley's pulley whirring along its cable, as a minecart rolls on its rails (vanilla's MinecartSoundInstance):
 * following the trolley, louder and higher the faster it runs, quiet while it stands, gone with it.
 */
final class ZiplineTrolleySound extends AbstractTickableSoundInstance {
    private final ZiplineTrolley trolley;

    ZiplineTrolleySound(ZiplineTrolley trolley) {
        super(TecSounds.ZIPLINE_ROLL.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.trolley = trolley;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.x = trolley.getX();
        this.y = trolley.getY();
        this.z = trolley.getZ();
    }

    @Override
    public boolean canPlaySound() {
        return !this.trolley.isSilent();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        if (this.trolley.isRemoved()) {
            this.stop();
            return;
        }
        this.x = this.trolley.getX();
        this.y = this.trolley.getY();
        this.z = this.trolley.getZ();
        // blocks a tick, as the client sees it run
        float speed = (float) Math.sqrt(this.trolley.distanceToSqr(this.trolley.xo, this.trolley.yo, this.trolley.zo));
        if (speed >= 0.01F && this.trolley.level().tickRateManager().runsNormally()) {
            float pace = Mth.clamp(speed / (float) ZiplineTrolley.TOP_SPEED, 0.0F, 1.0F);
            this.volume = 0.15F + 0.55F * pace;
            this.pitch = 0.7F + 0.6F * pace;
        } else {
            this.volume = 0.0F;
        }
    }
}
