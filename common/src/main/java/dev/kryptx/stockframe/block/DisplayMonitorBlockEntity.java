package dev.kryptx.stockframe.block;

import dev.kryptx.stockframe.Config;
import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.network.Codecs;
import dev.kryptx.stockframe.network.OpenMonitorConfigPayload;
import dev.kryptx.stockframe.notes.NoteCodecs;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StockEntry;
import dev.kryptx.stockframe.storage.StorageReader;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.platform.Services;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * One monitor block. Every monitor knows its place in its screen (column, row, screen width and height) and keeps a
 * copy of the screen's link and item picks, so a screen broken in two leaves both halves configured. Only the screen's
 * top-left monitor (the origin) reads storage and holds the rows: at most once a second, staggered so a wall of
 * screens does not all read on the same tick, and it only sends an update when something changed.
 *
 * <p>Two display modes: no picks = every item, largest first; picks = exactly those items in the chosen order with
 * their labels, including items the storage currently has none of (shown as 0).
 */
public class DisplayMonitorBlockEntity extends BlockEntity {

    /** Rows kept and sent to clients. Big screens show many of these at once. Range and refresh rate: {@link Config}. */
    public static final int MAX_ENTRIES = 64;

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
            return "screen.stockframe.status." + name().toLowerCase(Locale.ROOT);
        }
    }

    private BlockPos linkedPos;
    private List<SelectedItem> selection = List.of();
    private CountStyle countStyle = CountStyle.EXACT;
    /** Background and text colours; storage screens colour item names with the text colour. */
    private ScreenLook look = ScreenLook.DEFAULT_LOOK;
    /** Note Screens only: the player-written content (title, text, to-dos). */
    private NoteContent notes = NoteContent.EMPTY;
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
        if (monitor.isNoteScreen()) {
            return; // note screens show their own text; nothing to read
        }
        if (monitor.isOrigin() && Math.floorMod(level.getGameTime() + pos.hashCode(), Config.refreshTicks()) == 0) {
            monitor.refresh(level, false);
        }
    }

    /** Called by {@link MonitorGroups} when screens are (re)formed. Server side. */
    void joinScreen(
            int column, int row, int width, int height, BlockPos link, List<SelectedItem> picks, CountStyle style, NoteContent notes,
            ScreenLook look) {
        this.column = column;
        this.row = row;
        this.screenWidth = width;
        this.screenHeight = height;
        this.linkedPos = link;
        this.selection = picks;
        this.countStyle = style;
        this.notes = notes;
        this.look = look;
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
        BlockPos link = target.immutable();
        forEachMember(member -> member.linkedPos = link);
        refreshOrigin();
    }

    /** Replaces the whole screen's note content (already sanitized), keeping its colours. Server side. */
    public void configureNotes(NoteContent content) {
        configureNotes(content, originMonitor().look);
    }

    /** Replaces the whole screen's note content and colours (the note editor's Done). Server side. */
    public void configureNotes(NoteContent content, ScreenLook look) {
        ScreenLook before = originMonitor().look;
        forEachMember(member -> {
            member.notes = content;
            member.look = look;
        });
        originMonitor().sync();
        syncLookIfChanged(before, look);
    }

    /** Sets the whole screen's colours, keeping everything else (a dye right-click, v0.0.28). Server side. */
    public void setScreenLook(ScreenLook newLook) {
        ScreenLook before = originMonitor().look;
        forEachMember(member -> member.look = newLook);
        originMonitor().sync();
        syncLookIfChanged(before, newLook);
    }

    /**
     * Casing and bezel are drawn per BLOCK from each block's own look (v0.0.28), but {@link #sync()} on the origin only
     * updates players' copy of the origin. When the look changed, every block of the screen is re-sent. Server side.
     */
    private void syncLookIfChanged(ScreenLook before, ScreenLook after) {
        if (!before.equals(after)) {
            forEachMember(DisplayMonitorBlockEntity::sync);
        }
    }

    /** Ticks or unticks one to-do line on the whole screen. Server side. */
    public void toggleTodo(int lineIndex) {
        NoteContent toggled = originMonitor().notes.toggle(lineIndex);
        if (toggled != originMonitor().notes) {
            configureNotes(toggled);
        }
    }

    /** Sets the item picks, number style and colours of the whole screen (picks already validated). Server side. */
    public void configureScreen(List<SelectedItem> picks, CountStyle style, ScreenLook look) {
        ScreenLook before = originMonitor().look;
        List<SelectedItem> copy = List.copyOf(picks);
        forEachMember(member -> {
            member.selection = copy;
            member.countStyle = style;
            member.look = look;
        });
        refreshOrigin();
        syncLookIfChanged(before, look);
    }

    /** Sets the item picks and number style, keeping the screen's colours. Server side. */
    public void configureScreen(List<SelectedItem> picks, CountStyle style) {
        configureScreen(picks, style, originMonitor().look);
    }

    /** Sends {@code player} the item-picking menu for this monitor's screen. Server side. */
    public void openConfig(ServerPlayer player) {
        DisplayMonitorBlockEntity origin = originMonitor();
        List<StockEntry> available = List.of();
        if (origin.linkedPos != null && level != null && level.isLoaded(origin.linkedPos)
                && origin.linkedPos.closerThan(origin.worldPosition, Config.linkRange())) {
            StorageSnapshot snapshot = StorageReader.read(level, origin.linkedPos);
            if (snapshot != null) {
                available = snapshot.rows(OpenMonitorConfigPayload.MAX_AVAILABLE);
            }
        }
        Services.PLATFORM.sendToPlayer(player, new OpenMonitorConfigPayload(
                origin.worldPosition,
                origin.linkedPos != null,
                origin.linkedPos != null ? origin.linkedPos : BlockPos.ZERO,
                available,
                origin.selection,
                origin.countStyle,
                origin.look));
    }

    public boolean isOrigin() {
        return column == 0 && row == 0;
    }

    public NoteContent getNotes() {
        return notes;
    }

    /** True for Note Screens (player-written content) rather than storage screens. */
    public boolean isNoteScreen() {
        return getBlockState().getBlock() instanceof AbstractScreenBlock block && block.isNoteScreen();
    }

    public BlockPos getLinkedPos() {
        return linkedPos;
    }

    public List<SelectedItem> getSelection() {
        return selection;
    }

    public CountStyle getCountStyle() {
        return countStyle;
    }

    public ScreenLook getLook() {
        return look;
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

    /** Which way this monitor's screen faces and runs (walls, floors, ceilings). */
    public ScreenFrame frame() {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof AbstractScreenBlock block) {
            return block.frame(state);
        }
        return ScreenFrame.of(Direction.NORTH, Direction.UP); // block already gone; never rendered
    }

    /** Where the text sits along the front axis from the block centre (full block vs thin panel). */
    public float faceOffset() {
        return getBlockState().getBlock() instanceof AbstractScreenBlock block ? block.faceOffset() : 0.5F;
    }

    /** The whole screen's box, used by the renderer so a big screen is not culled when its origin is off-screen. */
    public AABB screenBounds() {
        BlockPos origin = originPos();
        BlockPos far = frame().step(origin, screenWidth - 1, screenHeight - 1);
        return new AABB(
                Math.min(origin.getX(), far.getX()), Math.min(origin.getY(), far.getY()), Math.min(origin.getZ(), far.getZ()),
                Math.max(origin.getX(), far.getX()) + 1, Math.max(origin.getY(), far.getY()) + 1, Math.max(origin.getZ(), far.getZ()) + 1);
    }

    /** The top-left block of the screen this monitor belongs to. */
    public BlockPos originPos() {
        return frame().step(worldPosition, -column, -row);
    }

    /** The screen's top-left monitor (this one if it cannot be found). */
    public DisplayMonitorBlockEntity originMonitor() {
        if (level != null && level.getBlockEntity(originPos()) instanceof DisplayMonitorBlockEntity origin) {
            return origin;
        }
        return this;
    }

    private void forEachMember(Consumer<DisplayMonitorBlockEntity> action) {
        if (level == null || level.isClientSide()) {
            return;
        }
        ScreenFrame frame = frame();
        BlockPos origin = originPos();
        for (int dy = 0; dy < screenHeight; dy++) {
            for (int dx = 0; dx < screenWidth; dx++) {
                if (level.getBlockEntity(frame.step(origin, dx, dy)) instanceof DisplayMonitorBlockEntity member) {
                    action.accept(member);
                    member.setChanged();
                }
            }
        }
    }

    private void refreshOrigin() {
        if (level != null && !level.isClientSide()) {
            originMonitor().refresh(level, true);
        }
    }

    private void refresh(Level level, boolean forceSync) {
        Status newStatus;
        List<StockEntry> newEntries = List.of();
        if (linkedPos == null) {
            newStatus = Status.NOT_LINKED;
        } else if (!linkedPos.closerThan(worldPosition, Config.linkRange())) {
            newStatus = Status.OUT_OF_RANGE;
        } else if (!level.isLoaded(linkedPos)) {
            newStatus = Status.NOT_LOADED;
        } else {
            StorageSnapshot snapshot = StorageReader.readShared(level, linkedPos);
            if (snapshot == null) {
                newStatus = Status.NO_STORAGE;
            } else {
                newStatus = Status.OK;
                newEntries = selection.isEmpty()
                        ? StorageReader.sharedRows(level, linkedPos, snapshot, MAX_ENTRIES)
                        : picked(snapshot);
            }
        }
        if (forceSync || newStatus != status || !newEntries.equals(entries)) {
            status = newStatus;
            entries = newEntries;
            sync();
        }
    }

    /** The picks in the chosen order, with labels; anything the storage has none of shows as 0. */
    private List<StockEntry> picked(StorageSnapshot snapshot) {
        return selection.stream()
                .limit(MAX_ENTRIES)
                .map(pick -> new StockEntry(
                        pick.kind(),
                        pick.item(),
                        snapshot.amountOf(pick.kind(), pick.item()),
                        snapshot.capacityOf(pick.kind()),
                        pick.label()))
                .toList();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // Same keys and codecs as the 26.1.2 and 1.21.1 versions, so a screen's data reads the same everywhere.
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        DynamicOps<Tag> ops = NbtOps.INSTANCE;
        if (linkedPos != null) {
            store(tag, ops, "Linked", BlockPos.CODEC, linkedPos);
        }
        store(tag, ops, "Selection", SelectedItem.LIST_CODEC, selection);
        store(tag, ops, "Numbers", Codecs.COUNT_STYLE, countStyle);
        // Always written, even when empty or default: a client applies an update ON TOP of what it has and keeps any
        // field that is absent, so a field left out when cleared would never clear on screen.
        store(tag, ops, "Notes", NoteCodecs.CONTENT, notes);
        store(tag, ops, "Look", Codecs.SCREEN_LOOK, look);
        tag.putString("Status", status.name());
        store(tag, ops, "Entries", StockEntry.LIST_CODEC, entries);
        tag.putInt("Column", column);
        tag.putInt("Row", row);
        tag.putInt("Width", screenWidth);
        tag.putInt("Height", screenHeight);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        DynamicOps<Tag> ops = NbtOps.INSTANCE;
        linkedPos = read(tag, ops, "Linked", BlockPos.CODEC).orElse(null);
        status = Status.parse(tag.contains("Status", Tag.TAG_STRING) ? tag.getString("Status") : Status.NOT_LINKED.name());
        entries = read(tag, ops, "Entries", StockEntry.LIST_CODEC).orElse(List.of());
        // Keep the current value when a field is absent. Partial data (a /setblock or /fill with only a link, a
        // schematic tool, another mod) is loaded AFTER the block was placed and grouped; defaulting would reset this
        // monitor into a stray 1x1 screen drawn over its real screen, or wipe the screen's picks.
        read(tag, ops, "Selection", SelectedItem.LIST_CODEC).ifPresent(value -> selection = List.copyOf(value));
        read(tag, ops, "Numbers", Codecs.COUNT_STYLE).ifPresent(value -> countStyle = value);
        read(tag, ops, "Notes", NoteCodecs.CONTENT).ifPresent(value -> notes = value);
        ScreenLook before = look;
        read(tag, ops, "Look", Codecs.SCREEN_LOOK).ifPresent(value -> look = value);
        // Casing and bezel are tints baked into the chunk mesh (v0.0.28): a change on the client must re-mesh the block.
        if (level != null && level.isClientSide() && (before.casing() != look.casing() || before.bezel() != look.bezel())) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
        if (tag.contains("Column", Tag.TAG_INT)) {
            column = tag.getInt("Column");
        }
        if (tag.contains("Row", Tag.TAG_INT)) {
            row = tag.getInt("Row");
        }
        if (tag.contains("Width", Tag.TAG_INT)) {
            screenWidth = Math.max(1, tag.getInt("Width"));
        }
        if (tag.contains("Height", Tag.TAG_INT)) {
            screenHeight = Math.max(1, tag.getInt("Height"));
        }
    }

    private static <T> void store(CompoundTag tag, DynamicOps<Tag> ops, String key, Codec<T> codec, T value) {
        codec.encodeStart(ops, value)
                .resultOrPartial(error -> StockFrame.LOGGER.warn("[{}] could not save {}: {}", StockFrame.MODID, key, error))
                .ifPresent(encoded -> tag.put(key, encoded));
    }

    private static <T> Optional<T> read(CompoundTag tag, DynamicOps<Tag> ops, String key, Codec<T> codec) {
        if (!tag.contains(key)) {
            return Optional.empty();
        }
        return codec.parse(ops, tag.get(key))
                .resultOrPartial(error -> StockFrame.LOGGER.warn("[{}] could not load {}: {}", StockFrame.MODID, key, error));
    }

    /**
     * Forge 1.20.1 culls block entity renderers by this box: the whole screen, so a big screen keeps drawing while its
     * origin block is out of view (1.21 asks the renderer instead). No @Override: this is Forge's own block entity
     * method (IForgeBlockEntity), which plain Minecraft lacks. Forge calls it; on Fabric nothing does.
     */
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return screenBounds();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }
}
