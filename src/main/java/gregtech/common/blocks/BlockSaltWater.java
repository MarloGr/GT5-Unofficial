package gregtech.common.blocks;

import java.util.Random;

import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Materials;

public class BlockSaltWater extends BlockFluidClassic {

    public BlockSaltWater(Fluid fluid) {
        super(fluid, Material.water);
        setBlockName("gt.blockfluid.saltwater");
        setHardness(100.0F);
        setLightOpacity(Blocks.water.getLightOpacity());
        setTickRate(5);
    }

    @Override
    public String getLocalizedName() {
        return Materials.SaltWater.getLocalizedName();
    }

    @Override
    public int getRenderType() {
        return Blocks.water.getRenderType();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
        return Blocks.water.shouldSideBeRendered(world, x, y, z, side);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        // The registered fluid supplies both icons.
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        IIcon icon = side <= 1 ? definedFluid.getStillIcon() : definedFluid.getFlowingIcon();
        return icon != null ? icon : Blocks.water.getIcon(side, meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
        // Water-derived placeholder textures retain the biome tint and are darkened by 25%.
        int color = Blocks.water.colorMultiplier(world, x, y, z);
        return ((color & 0xFEFEFE) >>> 1) + ((color & 0xFCFCFC) >>> 2);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(World world, int x, int y, int z, Random random) {
        world.spawnParticle(
            "bubble",
            x + random.nextDouble(),
            y + random.nextDouble(),
            z + random.nextDouble(),
            0.0D,
            0.1D,
            0.0D);
    }

    @Override
    public boolean canDisplace(IBlockAccess world, int x, int y, int z) {
        return !world.getBlock(x, y, z)
            .getMaterial()
            .isLiquid() && super.canDisplace(world, x, y, z);
    }

    @Override
    public boolean displaceIfPossible(World world, int x, int y, int z) {
        return !world.getBlock(x, y, z)
            .getMaterial()
            .isLiquid() && super.displaceIfPossible(world, x, y, z);
    }

    @Override
    protected boolean canFlowInto(IBlockAccess world, int x, int y, int z) {
        var block = world.getBlock(x, y, z);
        return block == this || (!block.getMaterial()
            .isLiquid() && super.canFlowInto(world, x, y, z));
    }

    private boolean isBelowOrAtSource(World world, int x, int y, int z) {
        // Forge can assign the same flow level to falling fluid and sideways spill.
        for (; y < world.getHeight() && world.getBlock(x, y, z) == this; y++) {
            if (world.getBlockMetadata(x, y, z) == 0) return true;
        }
        return false;
    }

    @Override
    public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
        boolean atSurface = world.isAirBlock(x, y + 1, z);
        double strength = isBelowOrAtSource(world, x, y, z) ? 1.0D : 0.25D;
        double acceleration = (atSurface ? 0.1D : 0.06D) * strength;
        double speedLimit = (atSurface ? 1.8D : 0.7D) * strength;
        if (entity.motionY < speedLimit) entity.motionY = Math.min(speedLimit, entity.motionY + acceleration);
        entity.fallDistance = 0.0F;
        if (entity instanceof EntityLivingBase) entity.setAir(300);
    }
}
