package immersive_aircraft.network.c2s;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;

/**
 * Bank angle from the controlling client.
 *
 * <p>{@code roll} is derived from the control input, so only the client that flies the aircraft
 * knows it. Synched entity data is server authoritative, which means a client cannot push a value
 * through it; without this message the server (and therefore every other player) sees a level
 * aircraft, and every server side calculation that goes through {@code getVehicleTransform()}
 * uses a roll of zero.
 */
public class RollMessage extends Message {
    private final int vehicleId;
    private final float roll;

    public RollMessage(int vehicleId, float roll) {
        this.vehicleId = vehicleId;
        this.roll = roll;
    }

    public RollMessage(FriendlyByteBuf b) {
        vehicleId = b.readVarInt();
        roll = b.readFloat();
    }

    @Override
    public void encode(FriendlyByteBuf b) {
        b.writeVarInt(vehicleId);
        b.writeFloat(roll);
    }

    @Override
    public void receive(Player e) {
        if (e.getRootVehicle() instanceof VehicleEntity entity && entity.getId() == vehicleId
            && entity.getControllingPassenger() == e && Float.isFinite(roll)) {
            entity.receiveRoll(roll);
        }
    }
}
