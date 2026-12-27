package cyberpython.client;

import cyberpython.Gear;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3f;

/** Объёмные части киберкостюма и второй кинжал. В модели игрока вверх это -Y, назад +Z. */
public class HornsFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final int GLOW = 15728880;
    private static final BlockState BLACK = cyberpython.Skins.BLACK.getDefaultState(),
            PLATE = cyberpython.Skins.METAL.getDefaultState(), GREEN = Blocks.LIME_CONCRETE.getDefaultState(),
            DARKGREEN = Blocks.GREEN_CONCRETE.getDefaultState(), LAMP = Blocks.SEA_LANTERN.getDefaultState();

    public HornsFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> c) {
        super(c);
    }

    @Override
    public void render(MatrixStack m, VertexConsumerProvider v, int light, AbstractClientPlayerEntity p, float limbAngle,
                       float limbDistance, float tickDelta, float progress, float headYaw, float headPitch) {
        if (p.isInvisible()) return;
        PlayerEntityModel<AbstractClientPlayerEntity> model = getContextModel();

        if (p.getEquippedStack(EquipmentSlot.HEAD).isOf(Gear.HELMET)) {
            m.push();
            model.head.rotate(m);
            box(m, v, light, PLATE, 0, -0.56, 0, 0.42f, 0.08f, 0.56f);        // гребень
            box(m, v, GLOW, GREEN, 0, -0.61, 0.02, 0.08f, 0.04f, 0.5f);
            box(m, v, GLOW, GREEN, 0, -0.3, -0.33, 0.42f, 0.07f, 0.03f);      // Т-образный визор
            box(m, v, GLOW, GREEN, 0, -0.18, -0.33, 0.08f, 0.2f, 0.03f);
            for (int s : new int[]{-1, 1}) {
                box(m, v, light, PLATE, s * 0.31, -0.24, 0, 0.1f, 0.3f, 0.3f);
                Vec3d a = new Vec3d(s * 0.24, -0.46, -0.05), b = new Vec3d(s * 0.33, -0.74, 0.18),
                        c = new Vec3d(s * 0.36, -0.8, 0.55);
                Boxes.link(m, v, light, BLACK, a, b, 0.13f, 0.15f);
                Boxes.link(m, v, light, PLATE, b, c, 0.09f, 0.1f);
                Boxes.link(m, v, GLOW, GREEN, c, c.add(s * 0.01, 0.02, 0.2), 0.05f, 0.05f);
            }
            m.pop();
        }
        if (p.getEquippedStack(EquipmentSlot.CHEST).isOf(Gear.CHEST)) {
            m.push();
            model.body.rotate(m);
            box(m, v, light, PLATE, 0, 0.2, -0.17, 0.52f, 0.3f, 0.1f);        // нагрудная плита
            box(m, v, GLOW, GREEN, 0, 0.23, -0.235, 0.12f, 0.12f, 0.04f);     // реактор
            for (int s : new int[]{-1, 1})
                Boxes.link(m, v, GLOW, DARKGREEN, new Vec3d(s * 0.22, 0.06, -0.23), new Vec3d(s * 0.06, 0.22, -0.23), 0.04f, 0.03f);
            box(m, v, light, BLACK, 0, 0.45, -0.15, 0.34f, 0.18f, 0.08f);
            box(m, v, light, PLATE, 0, 0.3, 0.2, 0.4f, 0.45f, 0.14f);         // ранец
            box(m, v, light, PLATE, 0, 0.01, 0, 0.58f, 0.07f, 0.36f);         // ворот
            for (int i = 0; i < 3; i++) {                                     // пластины пресса и рёбра
                box(m, v, light, PLATE, 0, 0.4 + i * 0.09, -0.19, 0.26f - i * 0.03f, 0.07f, 0.06f);
                for (int s : new int[]{-1, 1}) {
                    box(m, v, light, BLACK, s * 0.21, 0.4 + i * 0.09, -0.15, 0.12f, 0.05f, 0.08f);
                    box(m, v, GLOW, GREEN, s * 0.12, 0.14 + i * 0.12, 0.285, 0.05f, 0.08f, 0.02f);
                }
            }
            box(m, v, GLOW, GREEN, 0, 0.3, 0.28, 0.06f, 0.36f, 0.03f);
            m.pop();
            pauldron(m, v, light, model.rightArm, -1);
            pauldron(m, v, light, model.leftArm, 1);
        }
        if (p.getEquippedStack(EquipmentSlot.LEGS).isOf(Gear.LEGS)) {
            m.push();
            model.body.rotate(m);
            box(m, v, light, PLATE, 0, 0.72, 0, 0.6f, 0.12f, 0.34f);
            box(m, v, GLOW, GREEN, 0, 0.72, -0.18, 0.12f, 0.07f, 0.02f);
            m.pop();
            for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) {
                m.push();
                leg.rotate(m);
                box(m, v, light, PLATE, 0, 0.33, -0.16, 0.22f, 0.18f, 0.08f); // наколенник
                box(m, v, GLOW, GREEN, 0, 0.33, -0.205, 0.1f, 0.04f, 0.02f);
                box(m, v, light, BLACK, 0, 0.14, -0.02, 0.29f, 0.2f, 0.29f);  // набедренник
                box(m, v, light, PLATE, 0, 0.49, -0.04, 0.27f, 0.14f, 0.28f); // голень
                m.pop();
            }
        }
        if (p.getEquippedStack(EquipmentSlot.FEET).isOf(Gear.BOOTS)) {
            for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) {
                m.push();
                leg.rotate(m);
                box(m, v, light, BLACK, 0, 0.66, -0.02, 0.32f, 0.2f, 0.36f);
                box(m, v, GLOW, GREEN, 0, 0.58, -0.02, 0.34f, 0.03f, 0.38f);
                m.pop();
            }
        }
        if (Gear.heavy(p.getMainHandStack())) { // топор двумя руками, лезвие над правым плечом
            m.push();
            model.body.rotate(m);
            if (Gear.CLIENT_SPIN.containsKey(p.getId())) {
                m.translate(0, 0.35, -1.15);
                m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(-90));
            } else if (p.getHandSwingProgress(tickDelta) > 0) {
                float s = p.getHandSwingProgress(tickDelta), arm = Gear.chopArm(s);
                m.translate(0, 0.15 + Math.cos(arm) * 0.55, Math.sin(arm) * 0.55);
                m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(Gear.chopAxe(s)));
                m.translate(0, 0.6, 0);
                m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-90));
            } else {
                m.translate(-0.36, 0.07, -0.34);
                m.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(131));
                m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(180));
            }
            m.scale(0.85f, 0.85f, 0.85f);
            MinecraftClient.getInstance().getItemRenderer().renderItem(p, p.getMainHandStack(),
                    ModelTransformation.Mode.NONE, false, m, v, p.world, light, OverlayTexture.DEFAULT_UV, p.getId());
            m.pop();
        }
        if (p.isFallFlying() && p.getEquippedStack(EquipmentSlot.CHEST).isOf(Gear.CHEST)) wings(m, v, model, progress);
        if (p.getMainHandStack().isOf(Gear.DAGGERS) && p.getOffHandStack().isEmpty()) {
            m.push();
            boolean right = p.getMainArm() == Arm.RIGHT;
            model.setArmAngle(right ? Arm.LEFT : Arm.RIGHT, m);
            m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(-90));
            m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(180));
            m.translate((right ? -1 : 1) / 16.0, 0.125, -0.625);
            MinecraftClient.getInstance().getItemRenderer().renderItem(p, new ItemStack(Gear.DAGGER_LEFT),
                    right ? ModelTransformation.Mode.THIRD_PERSON_LEFT_HAND : ModelTransformation.Mode.THIRD_PERSON_RIGHT_HAND,
                    right, m, v, p.world, light, OverlayTexture.DEFAULT_UV, p.getId());
            m.pop();
        }
    }

    /** Крылья ангела, закреплённые на спине: двигаются вместе с игроком. */
    private void wings(MatrixStack m, VertexConsumerProvider v, PlayerEntityModel<AbstractClientPlayerEntity> model, float time) {
        BlockState feather = Blocks.LIME_CONCRETE.getDefaultState(), light = Blocks.SEA_LANTERN.getDefaultState(),
                bone = Blocks.GREEN_CONCRETE.getDefaultState();
        float flap = (float) Math.sin(time * 0.25) * 16;
        m.push();
        model.body.rotate(m);
        for (int s : new int[]{-1, 1}) {
            m.push();
            m.translate(s * 0.12, 0.18, 0.2);
            m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-s * (14 + flap)));
            Vec3d root = Vec3d.ZERO, elbow = new Vec3d(s * 0.8, -0.45, 0.03), tip = new Vec3d(s * 1.9, -0.2, 0.06);
            Boxes.link(m, v, GLOW, bone, root, elbow, 0.12f, 0.12f);
            Boxes.link(m, v, GLOW, bone, elbow, tip, 0.09f, 0.09f);
            for (int i = 0; i <= 12; i++) { // два слоя перьев
                double k = i / 12.0;
                Vec3d base = k < 0.45 ? root.add(elbow.multiply(k / 0.45)) : elbow.add(tip.subtract(elbow).multiply((k - 0.45) / 0.55));
                double len = 0.55 + Math.sin(k * Math.PI * 0.85) * 0.75;
                Vec3d end = base.add(s * (0.05 + k * 0.55), len, 0.02);
                Boxes.link(m, v, GLOW, feather, base.add(0, 0, i % 2 * 0.012), end, 0.17f, 0.025f);
                Boxes.link(m, v, GLOW, light, base.add(0, 0, 0.035), base.add(s * k * 0.2, len * 0.45, 0.035), 0.19f, 0.025f);
            }
            m.pop();
        }
        m.pop();
    }

    private void pauldron(MatrixStack m, VertexConsumerProvider v, int light, ModelPart arm, int s) {
        m.push();
        arm.rotate(m);
        box(m, v, light, PLATE, s * 0.1, -0.1, 0, 0.36f, 0.2f, 0.36f);
        box(m, v, light, BLACK, s * 0.16, 0.04, 0, 0.3f, 0.1f, 0.32f);
        box(m, v, GLOW, GREEN, s * 0.1, -0.21, 0, 0.28f, 0.03f, 0.08f);
        Boxes.link(m, v, light, BLACK, new Vec3d(s * 0.2, -0.16, 0), new Vec3d(s * 0.38, -0.34, 0.06), 0.08f, 0.14f);
        box(m, v, light, PLATE, s * 0.19, -0.02, 0, 0.26f, 0.09f, 0.4f);      // второй слой наплечника
        box(m, v, GLOW, GREEN, s * 0.28, -0.07, 0, 0.04f, 0.03f, 0.34f);
        box(m, v, light, BLACK, s * 0.06, 0.25, 0, 0.29f, 0.12f, 0.29f);
        box(m, v, light, PLATE, s * 0.07, 0.6, 0, 0.29f, 0.07f, 0.29f);       // перчатка
        box(m, v, light, PLATE, s * 0.07, 0.45, 0, 0.3f, 0.24f, 0.3f);        // наруч
        box(m, v, GLOW, GREEN, s * 0.23, 0.45, 0, 0.02f, 0.18f, 0.06f);
        m.pop();
    }

    private void box(MatrixStack m, VertexConsumerProvider v, int light, BlockState s,
                     double x, double y, double z, float sx, float sy, float sz) {
        Boxes.cube(m, v, light, s, new Vec3d(x, y, z), sx, sy, sz);
    }
}
