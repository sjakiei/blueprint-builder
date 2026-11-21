package com.blueprintbuilder.builder;

import com.blueprintbuilder.ServerConfig;
import com.blueprintbuilder.blueprint.BlockRules;
import com.blueprintbuilder.blueprint.Blueprint;
import com.blueprintbuilder.blueprint.Placement;
import com.blueprintbuilder.blueprint.ShellShape;
import com.blueprintbuilder.item.BlueprintItem;
import com.blueprintbuilder.registry.ModRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Holds the blueprint, where it goes, and the build progress. All building happens here on the server; the client
 * only receives a small summary (see {@link #getUpdateTag()}) for the GUI and the outline.
 */
public class BuilderBlockEntity extends BlockEntity implements MenuProvider {
    public static final int BUTTON_ROTATE = 6;
    public static final int BUTTON_MIRROR = 7;
    public static final int BUTTON_START = 8;
    public static final int BUTTON_PAUSE = 9;
    /** Buttons 0..5 move the blueprint one block in {@code Direction.from3DDataValue(id)} (down, up, N, S, W, E). */
    private static final int MAX_SHOWN = 18;
    private static final int MAX_SKIPS_PER_TICK = 256;
    private static final int RETRY_TICKS = 20;
    private static final GameProfile FALLBACK_PROFILE =
            new GameProfile(UUID.fromString("6b1c2f0e-4c8e-4a37-9a51-0d0b1b9e1b11"), "[Blueprint Builder]");

    private final ItemStackHandler inventory = createSlot(this::onBlueprintChanged);

    // Persisted state
    private BlockPos offset = BlockPos.ZERO;
    private Placement placement = Placement.NONE;
    private BuildStatus status = BuildStatus.IDLE;
    private int progress;
    private List<Item> missing = List.of();
    private List<BlockPos> blocked = List.of();
    private int blockedTotal;
    @Nullable
    private UUID ownerId;
    private String ownerName = "";

    // Server only, rebuilt when needed
    @Nullable
    private List<Entry> entries;
    private int cooldown;
    private int unsyncedSteps;

    // Client copy of the blueprint summary
    @Nullable
    private int[] clientSize;
    private String clientName = "";
    private int clientTotal;

    private record Entry(BlockPos pos, BlockState state) {
    }

    public BuilderBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.BUILDER_BE.get(), pos, state);
    }

    public static ItemStackHandler createSlot(Runnable onChange) {
        return new ItemStackHandler(1) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.getItem() instanceof BlueprintItem && BlueprintItem.size(stack) != null;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            protected void onContentsChanged(int slot) {
                onChange.run();
            }
        };
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    public void setOwner(GameProfile profile) {
        ownerId = profile.getId();
        ownerName = profile.getName() == null ? "" : profile.getName();
        setChanged();
    }

    // --- accessors used by the GUI and the renderer (both sides) ------------------------------------------------

    public BuildStatus status() {
        return status;
    }

    public int progress() {
        return progress;
    }

    public int total() {
        return level != null && level.isClientSide ? clientTotal : blueprintBlockCount();
    }

    public List<Item> missing() {
        return missing;
    }

    public List<BlockPos> blocked() {
        return blocked;
    }

    public int blockedTotal() {
        return blockedTotal;
    }

    public Placement placement() {
        return placement;
    }

    public String blueprintName() {
        return level != null && level.isClientSide ? clientName : BlueprintItem.name(inventory.getStackInSlot(0));
    }

    /** {sizeX, sizeY, sizeZ} of the blueprint as stored (before rotation), or null without a blueprint. */
    @Nullable
    public int[] blueprintSize() {
        return level != null && level.isClientSide ? clientSize : BlueprintItem.size(inventory.getStackInSlot(0));
    }

    /** World-space box the blueprint will occupy, or null without a blueprint. */
    @Nullable
    public AABB buildArea() {
        int[] size = blueprintSize();
        if (size == null) {
            return null;
        }
        BlockPos origin = worldPosition.offset(offset);
        return new AABB(origin, origin.offset(placement.width(size[0], size[2]), size[1], placement.depth(size[0], size[2])));
    }

    // --- GUI buttons (server) -------------------------------------------------------------------------------------

    public void handleButton(int id, Player player) {
        if (blueprintSize() == null) {
            return;
        }
        if (id == BUTTON_START) {
            start();
        } else if (id == BUTTON_PAUSE) {
            if (status.isRunning() || status == BuildStatus.NO_PERMISSION) {
                setStatus(BuildStatus.PAUSED);
            }
        } else if (status.isRunning()) {
            player.displayClientMessage(Component.translatable("message.blueprintbuilder.pause_first"), true);
        } else if (id >= 0 && id < 6) {
            tryMove(offset.relative(Direction.from3DDataValue(id)), placement, player);
        } else if (id == BUTTON_ROTATE) {
            int[] size = blueprintSize();
            Placement rotated = placement.rotatedClockwise();
            // Keep the centre of the footprint in place while rotating.
            int dx = (placement.width(size[0], size[2]) - rotated.width(size[0], size[2])) / 2;
            int dz = (placement.depth(size[0], size[2]) - rotated.depth(size[0], size[2])) / 2;
            tryMove(offset.offset(dx, 0, dz), rotated, player);
        } else if (id == BUTTON_MIRROR) {
            tryMove(offset, placement.toggledMirror(), player);
        }
    }

    private void tryMove(BlockPos newOffset, Placement newPlacement, Player player) {
        int[] size = blueprintSize();
        BlockPos origin = worldPosition.offset(newOffset);
        int w = newPlacement.width(size[0], size[2]);
        int d = newPlacement.depth(size[0], size[2]);
        if (origin.getY() < level.getMinBuildHeight() || origin.getY() + size[1] > level.getMaxBuildHeight()) {
            player.displayClientMessage(Component.translatable("message.blueprintbuilder.out_of_world"), true);
            return;
        }
        int max = ServerConfig.get(ServerConfig.MAX_BUILD_DISTANCE);
        if (distanceTo(origin, w, size[1], d) > max) {
            player.displayClientMessage(Component.translatable("message.blueprintbuilder.too_far", max), true);
            return;
        }
        offset = newOffset;
        placement = newPlacement;
        resetProgress();
    }

    /** Chebyshev distance from the builder to the nearest block of the box. */
    private int distanceTo(BlockPos origin, int w, int h, int d) {
        int dx = axisDistance(worldPosition.getX(), origin.getX(), origin.getX() + w - 1);
        int dy = axisDistance(worldPosition.getY(), origin.getY(), origin.getY() + h - 1);
        int dz = axisDistance(worldPosition.getZ(), origin.getZ(), origin.getZ() + d - 1);
        return Math.max(dx, Math.max(dy, dz));
    }

    private static int axisDistance(int value, int min, int max) {
        return value < min ? min - value : Math.max(0, value - max);
    }

    private void start() {
        if (status == BuildStatus.BUILDING) {
            return;
        }
        if (status == BuildStatus.DONE) {
            progress = 0;
        }
        List<Entry> list = entries();
        if (list == null) {
            return;
        }
        // Check everything that still has to be built before starting.
        List<BlockPos> found = new ArrayList<>();
        int count = 0;
        for (int i = progress; i < list.size(); i++) {
            Entry entry = list.get(i);
            BlockPos partner = BlockRules.partnerPos(entry.pos, entry.state);
            if (!level.isLoaded(entry.pos) || (partner != null && !level.isLoaded(partner))) {
                blocked = List.of();
                setStatus(BuildStatus.NOT_LOADED);
                return;
            }
            for (BlockPos pos : partner == null ? List.of(entry.pos) : List.of(entry.pos, partner)) {
                if (!canBuildAt(pos, entry.state)) {
                    count++;
                    if (found.size() < MAX_SHOWN) {
                        found.add(pos);
                    }
                }
            }
        }
        missing = List.of();
        if (count > 0) {
            blocked = found;
            blockedTotal = count;
            setStatus(BuildStatus.BLOCKED);
            forceSync();
            return;
        }
        blocked = List.of();
        blockedTotal = 0;
        cooldown = 0;
        setStatus(BuildStatus.BUILDING);
    }

    /** Free, or already the block we want (built earlier or placed by hand). */
    private boolean canBuildAt(BlockPos pos, BlockState target) {
        BlockState current = level.getBlockState(pos);
        return BlockRules.isFree(current) || current.is(target.getBlock());
    }

    private void resetProgress() {
        progress = 0;
        missing = List.of();
        blocked = List.of();
        blockedTotal = 0;
        entries = null;
        status = BuildStatus.IDLE;
        setChanged();
        forceSync();
    }

    private void onBlueprintChanged() {
        if (level == null || level.isClientSide) {
            return;
        }
        placement = Placement.NONE;
        int[] size = blueprintSize();
        offset = size == null ? BlockPos.ZERO : defaultOffset(size[0], size[2]);
        resetProgress();
    }

    /** Footprint starts right next to the builder on its FACING side, centred on the builder, same Y. */
    private BlockPos defaultOffset(int w, int d) {
        Direction facing = getBlockState().getValue(BuilderBlock.FACING);
        return switch (facing) {
            case NORTH -> new BlockPos(-w / 2, 0, -d);
            case SOUTH -> new BlockPos(-w / 2, 0, 1);
            case WEST -> new BlockPos(-w, 0, -d / 2);
            default -> new BlockPos(1, 0, -d / 2);
        };
    }

    // --- building (server) ---------------------------------------------------------------------------------------

    public void serverTick() {
        if (status == BuildStatus.BUILDING) {
            if (++cooldown >= ServerConfig.get(ServerConfig.TICKS_PER_BLOCK)) {
                cooldown = 0;
                step();
            }
        } else if (status == BuildStatus.MISSING_MATERIALS || status == BuildStatus.NOT_LOADED) {
            if (++cooldown >= RETRY_TICKS) {
                cooldown = 0;
                step();
            }
        }
    }

    private void step() {
        List<Entry> list = entries();
        if (list == null) {
            setStatus(BuildStatus.IDLE);
            return;
        }
        // Skip blocks that are already there (built before a restart, or placed by hand).
        int skips = 0;
        while (progress < list.size() && skips < MAX_SKIPS_PER_TICK) {
            Entry entry = list.get(progress);
            if (!level.isLoaded(entry.pos) || !level.getBlockState(entry.pos).is(entry.state.getBlock())) {
                break;
            }
            progress++;
            skips++;
        }
        if (progress >= list.size()) {
            progress = list.size();
            level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 1.2F);
            setStatus(BuildStatus.DONE);
            return;
        }

        Entry entry = list.get(progress);
        BlockPos partner = BlockRules.partnerPos(entry.pos, entry.state);
        if (!level.isLoaded(entry.pos) || (partner != null && !level.isLoaded(partner))) {
            setStatus(BuildStatus.NOT_LOADED);
            return;
        }
        BlockPos inTheWay = !BlockRules.isFree(level.getBlockState(entry.pos)) ? entry.pos
                : partner != null && !canBuildAt(partner, entry.state) ? partner : null;
        if (inTheWay != null) {
            pause(BuildStatus.BLOCKED, List.of(), List.of(inTheWay));
            return;
        }

        List<IItemHandler> inventories = neighbourInventories();
        Item item = BlockRules.item(entry.state);
        int cost = BlockRules.cost(entry.state);
        if (count(inventories, item) < cost) {
            pause(BuildStatus.MISSING_MATERIALS, findMissing(list, inventories, item), List.of());
            return;
        }
        if (!mayPlace(entry.pos) || (partner != null && !mayPlace(partner))) {
            pause(BuildStatus.NO_PERMISSION, List.of(), List.of(entry.pos));
            return;
        }

        extract(inventories, item, cost);
        level.setBlock(entry.pos, entry.state, Block.UPDATE_ALL);
        if (partner != null) {
            level.setBlock(partner, BlockRules.partnerState(entry.state), Block.UPDATE_ALL);
        }
        SoundType sound = entry.state.getSoundType(level, entry.pos, null);
        level.playSound(null, entry.pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        progress++;
        setChanged();

        if (status != BuildStatus.BUILDING) {
            missing = List.of();
            blocked = List.of();
            blockedTotal = 0;
            setStatus(BuildStatus.BUILDING);
        } else if (++unsyncedSteps >= 5) {
            forceSync();
        }
    }

    private void pause(BuildStatus newStatus, List<Item> newMissing, List<BlockPos> newBlocked) {
        boolean changed = status != newStatus || !missing.equals(newMissing) || !blocked.equals(newBlocked);
        missing = newMissing;
        blocked = newBlocked;
        blockedTotal = newBlocked.size();
        status = newStatus;
        cooldown = 0;
        if (changed) {
            setChanged();
            forceSync();
        }
    }

    /** All items still needed that none of the touching containers has (the current one always first). */
    private List<Item> findMissing(List<Entry> list, List<IItemHandler> inventories, Item current) {
        Set<Item> needed = new LinkedHashSet<>();
        needed.add(current);
        for (int i = progress; i < list.size() && needed.size() < 512; i++) {
            needed.add(BlockRules.item(list.get(i).state));
        }
        List<Item> result = new ArrayList<>();
        for (Item item : needed) {
            if (item == current || count(inventories, item) == 0) {
                result.add(item);
                if (result.size() >= MAX_SHOWN) {
                    break;
                }
            }
        }
        return result;
    }

    /** Lets claim/protection mods (e.g. FTB Chunks) veto the placement as if the owner placed it. */
    private boolean mayPlace(BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        GameProfile profile = ownerId == null ? FALLBACK_PROFILE
                : new GameProfile(ownerId, ownerName.isEmpty() ? "[Blueprint Builder]" : ownerName);
        FakePlayer fakePlayer = FakePlayerFactory.get(serverLevel, profile);
        fakePlayer.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
        BlockSnapshot snapshot = BlockSnapshot.create(serverLevel.dimension(), serverLevel, pos);
        return !ForgeEventFactory.onBlockPlace(fakePlayer, snapshot, Direction.UP);
    }

    private List<IItemHandler> neighbourInventories() {
        List<IItemHandler> result = new ArrayList<>(6);
        for (Direction side : Direction.values()) {
            BlockEntity neighbour = level.getBlockEntity(worldPosition.relative(side));
            if (neighbour != null && !(neighbour instanceof BuilderBlockEntity)) {
                neighbour.getCapability(ForgeCapabilities.ITEM_HANDLER, side.getOpposite()).ifPresent(result::add);
            }
        }
        return result;
    }

    private static int count(List<IItemHandler> inventories, Item item) {
        int total = 0;
        for (IItemHandler handler : inventories) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
        }
        return total;
    }

    private static void extract(List<IItemHandler> inventories, Item item, int amount) {
        for (IItemHandler handler : inventories) {
            for (int slot = 0; slot < handler.getSlots() && amount > 0; slot++) {
                if (handler.getStackInSlot(slot).is(item)) {
                    amount -= handler.extractItem(slot, amount, false).getCount();
                }
            }
        }
    }

    /** The blocks to place in world positions and build order: bottom layer first, full blocks before attached ones. */
    @Nullable
    private List<Entry> entries() {
        if (entries == null) {
            Blueprint blueprint = BlueprintItem.read(inventory.getStackInSlot(0));
            if (blueprint == null) {
                return null;
            }
            ShellShape shape = blueprint.shape();
            BlockPos origin = worldPosition.offset(offset);
            List<Entry> list = new ArrayList<>(blueprint.blockCount());
            blueprint.forEachBlock((rel, state) -> list.add(new Entry(
                    origin.offset(placement.transform(rel, shape.sizeX(), shape.sizeZ())),
                    placement.transform(state))));
            list.sort(Comparator.comparingInt((Entry e) -> e.pos.getY()).thenComparingInt(e -> isFullBlock(e.state) ? 0 : 1));
            entries = list;
        }
        return entries;
    }

    private static boolean isFullBlock(BlockState state) {
        try {
            return state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private int blueprintBlockCount() {
        ItemStack stack = inventory.getStackInSlot(0);
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getCompound("Blueprint").getInt("Blocks");
    }

    public void dropContents() {
        if (level != null) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), inventory.getStackInSlot(0));
            inventory.setStackInSlot(0, ItemStack.EMPTY);
        }
    }

    private void setStatus(BuildStatus newStatus) {
        if (status != newStatus) {
            status = newStatus;
            cooldown = 0;
            setChanged();
            forceSync();
        }
    }

    private void forceSync() {
        unsyncedSteps = 0;
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // --- menu -------------------------------------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.blueprintbuilder.blueprint_builder");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new BuilderMenu(id, playerInventory, this);
    }

    // --- save / load / sync -------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        writeShared(tag);
        if (ownerId != null) {
            tag.putUUID("Owner", ownerId);
            tag.putString("OwnerName", ownerName);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        inventory.deserializeNBT(tag.getCompound("Inventory"));
        readShared(tag);
        ownerId = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        entries = null;
    }

    /** Fields stored on disk and sent to the client. */
    private void writeShared(CompoundTag tag) {
        tag.putIntArray("Offset", new int[]{offset.getX(), offset.getY(), offset.getZ()});
        tag.putInt("Rotation", placement.rotation().ordinal());
        tag.putBoolean("Mirrored", placement.mirrored());
        tag.putInt("Status", status.ordinal());
        tag.putInt("Progress", progress);
        ListTag missingTag = new ListTag();
        for (Item item : missing) {
            missingTag.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(item).toString()));
        }
        tag.put("Missing", missingTag);
        tag.putLongArray("Blocked", blocked.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putInt("BlockedTotal", blockedTotal);
    }

    private void readShared(CompoundTag tag) {
        int[] o = tag.getIntArray("Offset");
        offset = o.length == 3 ? new BlockPos(o[0], o[1], o[2]) : BlockPos.ZERO;
        Rotation[] rotations = Rotation.values();
        int r = tag.getInt("Rotation");
        placement = new Placement(r >= 0 && r < rotations.length ? rotations[r] : Rotation.NONE, tag.getBoolean("Mirrored"));
        status = BuildStatus.byOrdinal(tag.getInt("Status"));
        progress = tag.getInt("Progress");
        List<Item> items = new ArrayList<>();
        for (Tag t : tag.getList("Missing", Tag.TAG_STRING)) {
            Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(t.getAsString()));
            if (item != Items.AIR) {
                items.add(item);
            }
        }
        missing = items;
        List<BlockPos> positions = new ArrayList<>();
        for (long l : tag.getLongArray("Blocked")) {
            positions.add(BlockPos.of(l));
        }
        blocked = positions;
        blockedTotal = tag.getInt("BlockedTotal");
    }

    /** What the client gets: everything for the GUI and outline, but not the (possibly big) blueprint itself. */
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        writeShared(tag);
        int[] size = blueprintSize();
        if (size != null) {
            tag.putIntArray("Size", size);
            tag.putString("Name", blueprintName());
            tag.putInt("Total", total());
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readShared(tag);
        int[] size = tag.getIntArray("Size");
        clientSize = size.length == 3 ? size : null;
        clientName = tag.getString("Name");
        clientTotal = tag.getInt("Total");
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            handleUpdateTag(tag);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) {
            BuilderTracker.add(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        BuilderTracker.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        BuilderTracker.remove(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        AABB area = buildArea();
        return area == null ? new AABB(worldPosition) : area.minmax(new AABB(worldPosition));
    }
}
