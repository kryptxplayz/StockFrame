package dev.kryptx.drawerscreen.block;

import dev.kryptx.drawerscreen.ModRegistry;
import dev.kryptx.drawerscreen.storage.StockEntry;
import dev.kryptx.drawerscreen.storage.StorageReader;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * One monitor block. Every monitor knows its place in its screen (column, row, screen width and height) and keeps a
 * copy of the screen's link, so a screen broken in two leaves both halves linked. Only the screen's top-left monitor
 * (the origin) reads storage and holds the rows: at most once a second, staggered so a wall of screens does not all
 * read on the same tick, and it only sends an update when something changed.
 */
public class DisplayMonitorBlockEntity extends BlockEntity {

    /** Maximum distance in blocks between a monitor and its storage. Becomes a config value in milestone 4. */
    public static final int RANGE = 64;
    /** Rows kept and sent to clients. Big screens show many of these at once. */
    public static final int MAX_ENTRIES = 64;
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

    // Place in the screen: column/row counted from the top-left as seen from the front.
    private int column;
    private int row;
    private int screenWidth = 1;
    private int screenHeight = 1;

    public DisplayMonitorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DISPLAY_MONITOR_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DisplayMonitorBlockEntity monitor) {
        if (monitor.isOrigin() && Math.floorMod(level.getGameTime() + pos.hashCode(), REFRESH_TICKS) == 0) {
            monitor.refresh(level, false);
        }
    }

    /** Called by {@link MonitorGroups} when screens are (re)formed. Server side. */
    void joinScreen(int column, int row, int width, int height, BlockPos link) {
        this.column = column;
        this.row = row;
        this.screenWidth = width;
        this.screenHeight = height;
        this.linkedPos = link;
        if (level == null) {
            return;
        }
        if (isOrigin()) {
            refresh(level, true);
        } else {
            status = Status.NOT_LINKED;
            entries = List.of();
            sync();
        }
    }

    /** Links the whole screen this monitor belongs to, whichever monitor was clicked. Server side. */
    public void linkScreen(BlockPos target) {
        if (level == null || level.isClientSide()) {
            return;
        }
        Direction right = MonitorGroups.screenRight(facing());
        BlockPos origin = originPos();
        for (int dy = 0; dy < screenHeight; dy++) {
            for (int dx = 0; dx < screenWidth; dx++) {
                if (level.getBlockEntity(origin.relative(right, dx).below(dy)) instanceof DisplayMonitorBlockEntity member) {
                    member.linkedPos = target.immutable();
                    member.setChanged();
                }
            }
        }
        if (level.getBlockEntity(origin) instanceof DisplayMonitorBlockEntity originMonitor) {
            originMonitor.refresh(level, true);
        }
    }

    public boolean isOrigin() {
        return column == 0 && row == 0;
    }

    public BlockPos getLinkedPos() {
        return linkedPos;
    }

    public Status getStatus() {
        return status;
    }

    public List<StockEntry> getEntries() {
        return entries;
    }

    public int getScreenWidth() {
        return screenWidth;
    }

    public int getScreenHeight() {
        return screenHeight;
    }

    public Direction facing() {
        return getBlockState().getValue(DisplayMonitorBlock.FACING);
    }

    /** The whole screen's box, used by the renderer so a big screen is not culled when its origin is off-screen. */
    public AABB screenBounds() {
        Direction right = MonitorGroups.screenRight(facing());
        BlockPos origin = originPos();
        BlockPos far = origin.relative(right, screenWidth - 1).below(screenHeight - 1);
        return new AABB(
                Math.min(origin.getX(), far.getX()), Math.min(origin.getY(), far.getY()), Math.min(origin.getZ(), far.getZ()),
                Math.max(origin.getX(), far.getX()) + 1, Math.max(origin.getY(), far.getY()) + 1, Math.max(origin.getZ(), far.getZ()) + 1);
    }

    private BlockPos originPos() {
        return worldPosition.relative(MonitorGroups.screenRight(facing()), -column).above(row);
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
            sync();
        }
    }

    private void sync() {
        setChanged();
        if (level != null) {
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
        output.putInt("Column", column);
        output.putInt("Row", row);
        output.putInt("Width", screenWidth);
        output.putInt("Height", screenHeight);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        linkedPos = input.read("Linked", BlockPos.CODEC).orElse(null);
        status = Status.parse(input.getStringOr("Status", Status.NOT_LINKED.name()));
        entries = input.read("Entries", StockEntry.LIST_CODEC).orElse(List.of());
        // Keep the current screen layout when a field is absent. Partial data (a /setblock or /fill with only a link,
        // a schematic tool, another mod) is loaded AFTER the block was placed and grouped; defaulting would reset this
        // monitor into a stray 1x1 screen drawn over its real screen.
        input.getInt("Column").ifPresent(value -> column = value);
        input.getInt("Row").ifPresent(value -> row = value);
        input.getInt("Width").ifPresent(value -> screenWidth = Math.max(1, value));
        input.getInt("Height").ifPresent(value -> screenHeight = Math.max(1, value));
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
