package dev.kryptx.stockframe.devtools;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.support.network.InWorldNetworkNodeContainer;
import com.refinedmods.refinedstorage.common.api.support.network.NetworkNodeContainerProvider;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.fabric.api.RefinedStorageFabricApi;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StorageReader;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

/**
 * DEV ONLY. Phase C harness scene (Refined Storage), in its own class for the same reason as {@link DevAe2Scene}: RS
 * types must never appear in {@link DevShots}, or dev runs without RS fail to load.
 *
 * <p>Builds an RS network (creative controller + 64k item storage block + 256-bucket fluid storage block + a cable),
 * inserts items and fluids through RS's own storage API, then links screens to the controller, a storage block and the
 * CABLE: each must show the whole network, including the network's energy. On Fabric RS counts fluids in droplets:
 * they go in as droplets and every screen must still read 64,000 mB of water (the PASS/FAIL line).
 */
final class DevRsScene {

    private DevRsScene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos controller = new BlockPos(x - 3, y, z - 3);
        BlockPos itemStorage = new BlockPos(x - 2, y, z - 3);
        BlockPos fluidStorage = new BlockPos(x - 4, y, z - 3);
        BlockPos cable = new BlockPos(x - 3, y + 1, z - 3);
        String monitor = "stockframe:display_monitor[facing=south]";

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("fill " + (x + 4) + " " + y + " " + (z + 8) + " " + (x + 6) + " " + y + " " + (z + 10) + " minecraft:glass");
        shots.cmd("setblock " + DevShots.at(controller) + " refinedstorage:creative_controller");
        shots.cmd("setblock " + DevShots.at(itemStorage) + " refinedstorage:64k_storage_block");
        shots.cmd("setblock " + DevShots.at(fluidStorage) + " refinedstorage:256b_fluid_storage_block");
        shots.cmd("setblock " + DevShots.at(cable) + " refinedstorage:cable");
        shots.pause(60); // let the network form
        shots.onServer(level -> {
            Network network = network(level, controller);
            if (network == null) {
                DevShots.LOG.warn("[devshot] RS network NOT formed");
                return;
            }
            StorageNetworkComponent storage = network.getComponent(StorageNetworkComponent.class);
            long iron = storage.insert(new ItemResource(Items.IRON_INGOT), 1500, Action.EXECUTE, Actor.EMPTY);
            long gold = storage.insert(new ItemResource(Items.GOLD_INGOT), 300, Action.EXECUTE, Actor.EMPTY);
            long redstone = storage.insert(new ItemResource(Items.REDSTONE), 2000, Action.EXECUTE, Actor.EMPTY);
            long emerald = storage.insert(new ItemResource(Items.EMERALD), 7, Action.EXECUTE, Actor.EMPTY);
            long perMb = FluidConstants.BUCKET / 1000; // 81 droplets
            long water = storage.insert(new FluidResource(Fluids.WATER), 64_000 * perMb, Action.EXECUTE, Actor.EMPTY) / perMb;
            long lava = storage.insert(new FluidResource(Fluids.LAVA), 9_000 * perMb, Action.EXECUTE, Actor.EMPTY) / perMb;
            DevShots.LOG.info("[devshot] RS inserted iron={} gold={} redstone={} emerald={} water={} lava={}",
                    iron, gold, redstone, emerald, water, lava);
            DevShots.LOG.info("[devshot] Linker accepts controller={} storage={} cable={}",
                    StorageReader.hasAnyStorage(level, controller), StorageReader.hasAnyStorage(level, itemStorage),
                    StorageReader.hasAnyStorage(level, cable));
        });

        shots.cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(controller));        // A: controller
        shots.cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(itemStorage)); // B: storage block, picks
        shots.cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 12) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(cable));    // C: cable
        shots.pause(10);
        shots.configure(new BlockPos(x + 5, y + 2, z), List.of(
                new SelectedItem(ResourceKind.ENERGY, StorageReader.ENERGY_ID, "RS power"),
                new SelectedItem(ResourceKind.ITEM, DevShots.id("iron_ingot"), "Iron (RS)"),
                new SelectedItem(ResourceKind.FLUID, DevShots.id("water"), ""),
                new SelectedItem(ResourceKind.ITEM, DevShots.id("emerald"), "")), CountStyle.GROUPED);

        shots.pause(40);
        shots.onServer(level -> { // what StockFrame reads from each linked block
            boolean pass = true;
            for (BlockPos linked : List.of(controller, itemStorage, cable)) {
                dev.kryptx.stockframe.storage.StorageSnapshot s = StorageReader.read(level, linked);
                long iron = s == null ? -1 : s.amountOf(ResourceKind.ITEM, DevShots.id("iron_ingot"));
                long water = s == null ? -1 : s.amountOf(ResourceKind.FLUID, DevShots.id("water"));
                pass &= iron == 1500 && water == 64_000 && s.hasEnergy();
                DevShots.LOG.info("[devshot] c read at {}: iron {}, water {} mB, energy {}", linked, iron, water,
                        s == null ? "-" : s.energy());
            }
            DevShots.LOG.info("[devshot] c {} every linked block shows the whole network (1500 iron, 64000 mB water, energy)",
                    pass ? "PASS" : "FAIL");
        });
        shots.cmd("tp @s " + (x + 5) + ".5 " + (y + 1) + " " + (z + 9) + ".5 180 0");
        shots.pause(30);
        shots.shot("c-1-rs");

        shots.cmd("fill " + (x - 5) + " " + (y - 1) + " " + (z - 4) + " " + (x + 13) + " " + (y + 3) + " " + (z + 11) + " minecraft:air");
        shots.cmd("kill @e[type=item,x=" + x + ",y=" + y + ",z=" + z + ",distance=..30]");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    private static Network network(ServerLevel level, BlockPos pos) {
        var lookup = RefinedStorageFabricApi.INSTANCE.getNetworkNodeContainerProviderLookup();
        for (Direction side : Direction.values()) {
            NetworkNodeContainerProvider provider = lookup.find(level, pos, side);
            if (provider == null) {
                continue;
            }
            for (InWorldNetworkNodeContainer container : provider.getContainers()) {
                if (container.getNode() != null && container.getNode().getNetwork() != null) {
                    return container.getNode().getNetwork();
                }
            }
        }
        return null;
    }
}
