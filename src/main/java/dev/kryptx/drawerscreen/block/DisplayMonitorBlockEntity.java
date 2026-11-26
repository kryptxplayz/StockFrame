package dev.kryptx.drawerscreen.block;

import dev.kryptx.drawerscreen.ModRegistry;
import dev.kryptx.drawerscreen.storage.StockEntry;
import dev.kryptx.drawerscreen.storage.StorageReader;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Holds a monitor's link and the counts it shows. The server refreshes them at most once a second (staggered per
 * monitor so a wall of screens does not all read on the same tick) and only sends an update when something changed.
 */
public class DisplayMonitorBlockEntity extends BlockEntity {

    /** Maximum distance in blocks between a monitor and its storage. Becomes a config value in milestone 4. */
    public static final int RANGE = 64;
    /** Rows kept and sent to clients. A 1x1 screen shows the first few; bigger screens arrive in milestone 2. */
    public static final int MAX_ENTRIES = 32;
    private static final int REFRESH_TICKS = 20;

    public enum Status {
        NOT_LINKED,
        OK,
        OUT_OF_RANGE,
        NOT_LOADED,
        NO_STORAGE;

        static Status parse(String name) {
            try {
                return Status.valueOf(name);
            } catch (IllegalArgumentException e) {
                return NOT_LINKED;
            }
        }

        public String translationKey() {
            return "screen.drawerscreen.status." + name().toLowerCase(Locale.ROOT);
        }
    }

    private BlockPos linkedPos;
    private Status status = Status.NOT_LINKED;
    private List<StockEntry> entries = List.of();

    public DisplayMonitorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DISPLAY_MONITOR_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DisplayMonitorBlockEntity monitor) {
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), REFRESH_TICKS) == 0) {
            monitor.refresh(level, false);
        }
    }

    /** Points this monitor at a storage block and refreshes immediately. Server side only. */
    public void setLink(BlockPos target) {
        linkedPos = target.immutable();
        if (level != null && !level.isClientSide()) {
            refresh(level, true);
        }
    }

    public Status getStatus() {
        return status;
    }

    public List<StockEntry> getEntries() {
        return entries;
    }

    private void refresh(Level level, boolean forceSync) {
        Status newStatus;
        List<StockEntry> newEntries = List.of();
        if (linkedPos == null) {
            newStatus = Status.NOT_LINKED;
        } else if (!linkedPos.closerThan(worldPosition, RANGE)) {
            newStatus = Status.OUT_OF_RANGE;
        } else if (!level.isLoaded(linkedPos)) {
            newStatus = Status.NOT_LOADED;
        } else {
            ResourceHandler<ItemResource> handler = StorageReader.find(level, linkedPos);
            if (handler == null) {
                newStatus = Status.NO_STORAGE;
            } else {
                newStatus = Status.OK;
                newEntries = StorageReader.totals(handler, MAX_ENTRIES);
            }
        }
        if (forceSync || newStatus != status || !newEntries.equals(entries)) {
            status = newStatus;
            entries = newEntries;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (linkedPos != null) {
            output.store("Linked", BlockPos.CODEC, linkedPos);
        }
        output.putString("Status", status.name());
        output.store("Entries", StockEntry.LIST_CODEC, entries);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        linkedPos = input.read("Linked", BlockPos.CODEC).orElse(null);
        status = Status.parse(input.getStringOr("Status", Status.NOT_LINKED.name()));
        entries = input.read("Entries", StockEntry.LIST_CODEC).orElse(List.of());
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }
}
