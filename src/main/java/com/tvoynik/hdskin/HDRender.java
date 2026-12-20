package com.tvoynik.hdskin;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class HDRender extends RenderPlayer {

    public HDRender(RenderManager rm, boolean slim) {
        super(rm, slim);
    }

    @Override
    public ResourceLocation getEntityTexture(AbstractClientPlayer p) {
        ResourceLocation r = ClientSkins.get(p.getUniqueID());
        return r != null ? r : super.getEntityTexture(p);
    }

    @Override
    public void renderRightArm(AbstractClientPlayer p) {
        bindHD(p);
        super.renderRightArm(p);
    }

    @Override
    public void renderLeftArm(AbstractClientPlayer p) {
        bindHD(p);
        super.renderLeftArm(p);
    }

    private void bindHD(AbstractClientPlayer p) {
        ResourceLocation r = ClientSkins.get(p.getUniqueID());
        if (r != null) bindTexture(r);
    }
}
