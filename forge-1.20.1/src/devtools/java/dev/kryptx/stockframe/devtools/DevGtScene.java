package dev.kryptx.stockframe.devtools;

import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.forge.GTCapability;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.StorageReader;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * DEV ONLY. Scene {@code g5} (GregTech CEu, Forge 1.20.1), in its OWN class so DevShots never names a GregTech type.
 * Places an LV Electric Furnace, charges its energy buffer through GregTech's own API, links a screen to it and checks
 * on the server that StockFrame reads the stored EU and the capacity as an EU row. Logs "[devshot] g5 PASS/FAIL".
 */
final class DevGtScene {

    private static final long CHARGE = 1_000;

    private DevGtScene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 2;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos machine = new BlockPos(x, y, z - 2);
        BlockPos screen = new BlockPos(x, y, z);
        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("setblock " + DevShots.at(machine) + " gtceu:lv_electric_furnace");
        shots.pause(10);
        long[] capacity = new long[1];
        shots.onServer(level -> {
            IEnergyContainer energy = null;
            if (level.getBlockEntity(machine) != null) {
                for (Direction side : Direction.values()) {
                    energy = level.getBlockEntity(machine).getCapability(GTCapability.CAPABILITY_ENERGY_CONTAINER, side).resolve().orElse(null);
                    if (energy != null) {
                        break;
                    }
                }
            }
            if (energy == null) {
                DevShots.LOG.info("[devshot] g5 FAIL no GregTech energy container on the furnace");
                return;
            }
            energy.changeEnergy(CHARGE);
            capacity[0] = energy.getEnergyCapacity();
            DevShots.LOG.info("[devshot] g5 charged the furnace: {} / {} EU", energy.getEnergyStored(), capacity[0]);
        });
        shots.cmd("setblock " + DevShots.at(screen) + " stockframe:display_monitor[facing=south]" + DevShots.link(machine));
        shots.pause(50);
        shots.onServer(level -> {
            boolean linkable = StorageReader.hasAnyStorage(level, machine);
            StorageSnapshot snapshot = StorageReader.read(level, machine);
            long eu = snapshot == null ? -1 : snapshot.amountOf(ResourceKind.EU, StorageReader.EU_ID);
            long cap = snapshot == null ? -1 : snapshot.capacityOf(ResourceKind.EU);
            boolean pass = linkable && eu == CHARGE && cap == capacity[0] && cap > 0;
            DevShots.LOG.info("[devshot] g5 {} Linker accepts the furnace={}, StockFrame reads {} / {} EU (expected {} / {})",
                    pass ? "PASS" : "FAIL", linkable, eu, cap, CHARGE, capacity[0]);
        });
        shots.cmd("tp @s " + (x + 0.5) + " " + (y - 1) + " " + (z + 3.5) + " 180 10");
        shots.pause(30);
        shots.shot("g5-1-gregtech-eu");
        shots.cmd("fill " + (x - 1) + " " + (y - 1) + " " + (z - 3) + " " + (x + 1) + " " + (y + 1) + " " + (z + 1) + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }
}
