package dev.kryptx.stockframe.devtools;

import com.hollingsworth.arsnouveau.api.source.ISourceTile;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * DEV ONLY. Phase F4 scene (Ars Nouveau source), in its OWN class like the other mod scenes: every Ars type the scene
 * needs lives here, so {@link DevShots} never mentions one (it calls {@link #plan} only when Ars Nouveau is loaded).
 *
 * <p>Two Source Jars: one at 4,200 and one full. Screens: A (jar 1, auto) must read "Source 4200 / 10000 Source";
 * B (jar 1, picks) source labelled "Mana" plus energy at 0; C (the full jar, auto). Then the menu: source in storage,
 * and "Source" in the everything list.
 */
final class DevArsScene {

    private DevArsScene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos jar = new BlockPos(x - 2, y, z - 2);
        BlockPos fullJar = new BlockPos(x + 11, y, z - 2);
        String monitor = "stockframe:display_monitor[facing=south]";

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("setblock " + DevShots.at(jar) + " ars_nouveau:source_jar");
        shots.cmd("setblock " + DevShots.at(fullJar) + " ars_nouveau:source_jar");
        shots.pause(10);
        shots.onServer(level -> {
            if (!(level.getBlockEntity(jar) instanceof ISourceTile first) || !(level.getBlockEntity(fullJar) instanceof ISourceTile second)) {
                DevShots.LOG.warn("[devshot] Ars source jars NOT found at {} / {}", jar, fullJar);
                return;
            }
            first.setSource(4_200);
            second.setSource(second.getMaxSource());
            DevShots.LOG.info("[devshot] Ars jars hold {} / {} and {} / {}", first.getSource(), first.getMaxSource(),
                    second.getSource(), second.getMaxSource());
            DevShots.LOG.info("[devshot] Linker accepts jar={} fullJar={}",
                    StorageReader.hasAnyStorage(level, jar), StorageReader.hasAnyStorage(level, fullJar));
        });

        shots.cmd("fill " + (x + 4) + " " + y + " " + (z + 8) + " " + (x + 6) + " " + y + " " + (z + 10) + " minecraft:glass");
        shots.cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(jar)); // A
        shots.cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(jar)); // B
        shots.cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 12) + " " + (y + 1) + " " + z + " " + monitor + DevShots.link(fullJar)); // C
        shots.pause(10);
        shots.configure(new BlockPos(x + 5, y + 2, z), List.of(
                new SelectedItem(ResourceKind.SOURCE, StorageReader.SOURCE_ID, "Mana"),
                new SelectedItem(ResourceKind.ENERGY, StorageReader.ENERGY_ID, "")), CountStyle.GROUPED);

        shots.pause(40);
        shots.onServer(level -> { // what StockFrame reads (Forge 1.20.1: through ISourceTile)
            dev.kryptx.stockframe.storage.StorageSnapshot snapshot = StorageReader.read(level, jar);
            long source = snapshot == null ? -1 : snapshot.amountOf(ResourceKind.SOURCE, StorageReader.SOURCE_ID);
            long capacity = snapshot == null ? -1 : snapshot.capacityOf(ResourceKind.SOURCE);
            boolean pass = source == 4_200 && capacity > 4_200;
            DevShots.LOG.info("[devshot] f4 {} StockFrame reads {} / {} source (expected 4200 / the jar's capacity)",
                    pass ? "PASS" : "FAIL", source, capacity);
        });
        shots.cmd("tp @s " + (x + 5) + ".5 " + (y + 1) + " " + (z + 9) + ".5 180 0");
        shots.pause(30);
        shots.shot("f4-1-source");

        shots.openMenu(new BlockPos(x, y + 2, z)); // screen A
        shots.pause(20);
        shots.shot("f4-2-menu");
        shots.click("screen.stockframe.config.source_storage"); // -> "Showing: everything"
        shots.searchMenu("source");
        shots.pause(10);
        shots.shot("f4-3-menu-everything");
        shots.closeScreen();

        shots.cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 13) + " " + (y + 3) + " " + (z + 11) + " minecraft:air");
        shots.cmd("kill @e[type=item,x=" + x + ",y=" + y + ",z=" + z + ",distance=..30]");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }
}
