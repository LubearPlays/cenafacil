package cenafacil;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;

/** Um "boneco" que repete uma gravação. Só existe no seu jogo. */
public class Actor extends OtherClientPlayerEntity {
    private final Identifier skin;
    private final String model;
    private final List<Frame> frames;
    private int index = 0;

    public Actor(ClientWorld world, String name, Identifier skin, String model, List<Frame> frames) {
        super(world, new GameProfile(UUID.randomUUID(), name));
        this.skin = skin;
        this.model = model;
        this.frames = frames;
        getDataTracker().set(PLAYER_MODEL_PARTS, (byte) 127);
        Frame f = frames.get(0);
        refreshPositionAndAngles(f.x, f.y, f.z, f.yaw, f.pitch);
        headYaw = prevHeadYaw = f.head;
        bodyYaw = prevBodyYaw = f.body;
    }

    @Override
    public Identifier getSkinTexture() {
        return skin;
    }

    @Override
    public String getModel() {
        return model;
    }

    @Override
    public void tick() {
        Frame f = frames.get(Math.min(index, frames.size() - 1));
        boolean moving = index < frames.size();
        setPosition(f.x, f.y, f.z);
        setYaw(f.yaw);
        setPitch(f.pitch);
        setSneaking(f.sneak);
        setSprinting(f.sprint);
        setSwimming(f.swim);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            equipStack(slot, f.items[slot.ordinal()]);
        }
        if (moving && f.swing) swingHand(Hand.MAIN_HAND);
        index++;
        super.tick();
        headYaw = f.head;
        bodyYaw = f.body;
    }
}
