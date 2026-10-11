package gregtech.common.items;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDispenser;
import net.minecraft.dispenser.BehaviorDefaultDispenseItem;
import net.minecraft.dispenser.IBehaviorDispenseItem;
import net.minecraft.dispenser.IBlockSource;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.common.blocks.BlockSaltWater;

public class ItemSaltWaterBucket extends ItemBucket {

    private final BlockSaltWater saltWater;
    private final OrePrefixes prefix;
    private final ItemStack emptyBucket;

    public ItemSaltWaterBucket(BlockSaltWater saltWater) {
        this(saltWater, OrePrefixes.bucket, new ItemStack(Items.bucket), "minecraft:bucket_water");
    }

    public ItemSaltWaterBucket(BlockSaltWater saltWater, OrePrefixes prefix, ItemStack emptyBucket, String texture) {
        super(saltWater);
        this.saltWater = saltWater;
        this.prefix = prefix;
        this.emptyBucket = emptyBucket.copy();
        setUnlocalizedName("gt.saltwater.bucket");
        setTextureName(texture);
        setContainerItem(emptyBucket.getItem());
    }

    // Placeholder artwork: reuse each water bucket texture with a darker tint until final assets are supplied.
    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int pass) {
        return 0xBFBFBF;
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        return prefix.getLocalizedNameForItem(Materials.SaltWater);
    }

    @SubscribeEvent
    public void fillBucket(FillBucketEvent event) {
        MovingObjectPosition hit = event.target;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
            || FluidContainerRegistry.isFilledContainer(event.current)) return;
        int x = hit.blockX;
        int y = hit.blockY;
        int z = hit.blockZ;
        if (event.world.getBlock(x, y, z) != saltWater) return;
        // Vanilla treats every Material.water source as fresh water. Own the entire pickup path.
        ItemStack filled = FluidContainerRegistry
            .fillFluidContainer(new FluidStack(saltWater.getFluid(), 1000), event.current);
        FluidStack contents = FluidContainerRegistry.getFluidForFilledItem(filled);
        if (contents == null || contents.amount != 1000
            || !saltWater.canDrain(event.world, x, y, z)
            || !event.world.canMineBlock(event.entityPlayer, x, y, z)
            || !event.entityPlayer.canPlayerEdit(x, y, z, hit.sideHit, event.current)) {
            event.setCanceled(true);
            return;
        }
        if (!event.world.isRemote) saltWater.drain(event.world, x, y, z, true);
        event.result = filled;
        event.setResult(Event.Result.ALLOW);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        ItemStack result = super.onItemRightClick(stack, world, player);
        return result.getItem() == Items.bucket ? emptyBucket.copy() : result;
    }

    @Override
    public ItemStack getContainerItem(ItemStack stack) {
        return emptyBucket.copy();
    }

    public void registerDispenserBehavior() {
        IBehaviorDispenseItem placement = (IBehaviorDispenseItem) BlockDispenser.dispenseBehaviorRegistry
            .getObject(Items.water_bucket);
        BlockDispenser.dispenseBehaviorRegistry.putObject(this, (IBehaviorDispenseItem) (source, stack) -> {
            ItemStack result = placement.dispense(source, stack);
            return result.getItem() == Items.bucket ? emptyBucket.copy() : result;
        });
        IBehaviorDispenseItem fallback = (IBehaviorDispenseItem) BlockDispenser.dispenseBehaviorRegistry
            .getObject(emptyBucket.getItem());
        BehaviorDefaultDispenseItem pickup = new BehaviorDefaultDispenseItem() {

            @Override
            protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
                EnumFacing facing = BlockDispenser.func_149937_b(source.getBlockMetadata());
                int x = source.getXInt() + facing.getFrontOffsetX();
                int y = source.getYInt() + facing.getFrontOffsetY();
                int z = source.getZInt() + facing.getFrontOffsetZ();
                if (!saltWater.canDrain(source.getWorld(), x, y, z)) return super.dispenseStack(source, stack);
                saltWater.drain(source.getWorld(), x, y, z, true);
                ItemStack filled = new ItemStack(ItemSaltWaterBucket.this);
                if (--stack.stackSize == 0) return filled;
                if (((TileEntityDispenser) source.getBlockTileEntity()).func_146019_a(filled) < 0) {
                    super.dispenseStack(source, filled);
                }
                return stack;
            }
        };
        BlockDispenser.dispenseBehaviorRegistry
            .putObject(emptyBucket.getItem(), (IBehaviorDispenseItem) (source, stack) -> {
                EnumFacing facing = BlockDispenser.func_149937_b(source.getBlockMetadata());
                Block target = source.getWorld()
                    .getBlock(
                        source.getXInt() + facing.getFrontOffsetX(),
                        source.getYInt() + facing.getFrontOffsetY(),
                        source.getZInt() + facing.getFrontOffsetZ());
                return target == saltWater ? pickup.dispense(source, stack) : fallback.dispense(source, stack);
            });
    }

    public ItemStack placeCell(ItemStack stack, World world, EntityPlayer player) {
        if (world.isRemote || super.onItemRightClick(stack, world, player).getItem() != Items.bucket) return stack;
        ItemStack empty = ItemList.Cell_Empty.get(1);
        if (--stack.stackSize == 0) return empty;
        if (!player.inventory.addItemStackToInventory(empty)) player.dropPlayerItemWithRandomChoice(empty, false);
        return stack;
    }

    @Override
    public boolean tryPlaceContainedLiquid(World world, int x, int y, int z) {
        Block target = world.getBlock(x, y, z);
        if (target == saltWater && world.getBlockMetadata(x, y, z) == 0) return false;
        if (world.provider.isHellWorld)
            return ((ItemBucket) Items.water_bucket).tryPlaceContainedLiquid(world, x, y, z);
        return super.tryPlaceContainedLiquid(world, x, y, z);
    }
}
