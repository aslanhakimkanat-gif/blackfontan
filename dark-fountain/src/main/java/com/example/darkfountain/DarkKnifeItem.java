package com.example.darkfountain;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Зажать ПКМ по земле в темноте: открыть фонтан. ПКМ по фонтану: закрыть. */
public class DarkKnifeItem extends Item {
    private static final int MAX_LIGHT = 7;     // светлее этого фонтан не открыть
    private static final int CHARGE_TICKS = 40; // сколько держать ПКМ (20 тиков = 1 секунда)

    private static final DustParticleEffect WHITE_STAR = new DustParticleEffect(new Vector3f(1f, 1f, 1f), 0.8f);
    private static final DustParticleEffect GOLD = new DustParticleEffect(new Vector3f(1f, 0.8f, 0.2f), 0.5f);

    /** Куда каждый игрок целится, пока держит нож (используется только сервером). */
    private final Map<UUID, BlockPos> targets = new HashMap<>();

    public DarkKnifeItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        BlockPos clicked = context.getBlockPos();
        PlayerEntity player = context.getPlayer();
        if (player == null || !player.getAbilities().allowModifyWorld) {
            return ActionResult.PASS;
        }

        if (world.getBlockState(clicked).isOf(FountainMod.FOUNTAIN)) {
            if (world instanceof ServerWorld serverWorld) {
                if (serverWorld.getRegistryKey().equals(DarkWorld.KEY)) {
                    DarkWorld.seal(serverWorld, clicked); // в Тёмном мире фонтан запечатывается
                } else {
                    LightLeak.restore(serverWorld, clicked, net.minecraft.block.Blocks.COARSE_DIRT);
                    world.removeBlock(clicked, false);
                    world.playSound(null, clicked, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 1f, 0.7f);
                }
            }
            return ActionResult.success(world.isClient);
        }
        if (world.getBlockState(clicked).isOf(FountainMod.SEALED)) {
            if (!world.isClient) {
                world.setBlockState(clicked, FountainMod.FOUNTAIN.getDefaultState()); // распечатываем
                world.playSound(null, clicked, FountainMod.OPEN_SOUND, SoundCategory.BLOCKS, 1.5f, 1f);
            }
            return ActionResult.success(world.isClient);
        }

        BlockPos above = clicked.up();
        if (context.getSide() != Direction.UP || !hasRoom(world, above)) {
            return ActionResult.PASS;
        }
        if (!isDark(world, above)) {
            if (!world.isClient) {
                tooBright(player);
            }
            return ActionResult.FAIL;
        }

        if (!world.isClient) {
            targets.put(player.getUuid(), above.toImmutable());
            world.playSound(null, player.getBlockPos(), FountainMod.SHINE_SOUND, SoundCategory.BLOCKS, 1f, 1f);
        }
        player.setCurrentHand(context.getHand()); // начинаем удерживать
        return ActionResult.CONSUME;
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return CHARGE_TICKS;
    }

    /** Игрок поднимает нож над головой, как трезубец. */
    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.SPEAR;
    }

    /** Пока кнопка зажата, вихрь стягивается к месту удара. */
    @Override
    public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        BlockPos target = targets.get(user.getUuid());
        if (world instanceof ServerWorld serverWorld && target != null && remainingUseTicks % 2 == 0) {
            double x = target.getX() + 0.5;
            double z = target.getZ() + 0.5;
            double progress = 1.0 - (double) remainingUseTicks / CHARGE_TICKS;
            double radius = 2.2 * (1.0 - progress) + 0.2;
            for (int arm = 0; arm < 4; arm++) {
                double angle = progress * Math.PI * 4 + arm * Math.PI / 2;
                serverWorld.spawnParticles(ParticleTypes.END_ROD,
                        x + Math.cos(angle) * radius, target.getY() + 0.15 + progress,
                        z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
            }
            // Пять золотых звёзд появляются по одной и кружат над местом удара.
            int stars = Math.min(5, 1 + (int) (progress * 5.5));
            for (int i = 0; i < stars; i++) {
                double angle = i * Math.PI * 2 / 5 + progress * Math.PI;
                drawStar(serverWorld, user, x + Math.cos(angle) * 1.6,
                        target.getY() + 1.8, z + Math.sin(angle) * 1.6);
            }
            // Тьма просачивается из земли всё сильнее.
            serverWorld.spawnParticles(ParticleTypes.SQUID_INK, x, target.getY() + 0.1, z,
                    1 + (int) (progress * 6), 0.2, 0.05, 0.2, 0.02);
        }
    }

    /** Кнопку отпустили раньше времени: отмена. */
    @Override
    public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (world instanceof ServerWorld serverWorld) {
            targets.remove(user.getUuid());
            StopSoundS2CPacket stop = new StopSoundS2CPacket(
                    FountainMod.id("great_shine"), SoundCategory.BLOCKS);
            for (ServerPlayerEntity listener : serverWorld.getPlayers()) {
                listener.networkHandler.sendPacket(stop);
            }
        }
    }

    /** Кнопку удержали до конца: открываем фонтан. */
    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
            BlockPos target = targets.remove(player.getUuid());
            if (target != null && hasRoom(world, target)
                    && player.squaredDistanceTo(target.toCenterPos()) < 49) {
                if (isDark(world, target)) {
                    player.swingHand(player.getActiveHand(), true); // удар ножом
                    world.setBlockState(target, FountainMod.FOUNTAIN.getDefaultState());
                    burst(serverWorld, target, user);
                    player.getItemCooldownManager().set(this, 60);
                } else {
                    tooBright(player);
                }
            }
        }
        return stack;
    }

    /** Пятиконечная звезда из частиц, повёрнутая лицом к игроку. */
    static void drawStar(ServerWorld world, LivingEntity viewer, double x, double y, double z) {
        drawStar(world, viewer, x, y, z, GOLD, 0.4);
    }

    static void drawStar(ServerWorld world, LivingEntity viewer, double x, double y, double z,
                         DustParticleEffect color, double size) {
        double facing = Math.atan2(z - viewer.getZ(), x - viewer.getX()) + Math.PI / 2;
        for (int edge = 0; edge < 10; edge++) {
            double a1 = Math.PI / 2 + edge * Math.PI / 5;
            double a2 = a1 + Math.PI / 5;
            double r1 = edge % 2 == 0 ? size : size * 0.42; // чётные вершины: лучи
            double r2 = edge % 2 == 0 ? size * 0.42 : size;
            for (int step = 0; step < 3; step++) {
                double f = step / 3.0;
                double side = Math.cos(a1) * r1 * (1 - f) + Math.cos(a2) * r2 * f;
                double up = Math.sin(a1) * r1 * (1 - f) + Math.sin(a2) * r2 * f;
                world.spawnParticles(color, x + Math.cos(facing) * side, y + up,
                        z + Math.sin(facing) * side, 1, 0, 0, 0, 0);
            }
        }
    }

    private static boolean hasRoom(World world, BlockPos pos) {
        BlockPos ground = pos.down();
        return world.getBlockState(ground).isSideSolidFullSquare(world, ground, Direction.UP)
                && world.getBlockState(pos).isReplaceable();
    }

    /** Учитываются и факелы, и дневной свет. */
    private static boolean isDark(World world, BlockPos pos) {
        world.calculateAmbientDarkness();
        return world.getLightLevel(pos) <= MAX_LIGHT;
    }

    private static void tooBright(PlayerEntity player) {
        player.sendMessage(Text.literal("Здесь слишком светло. Нужно тёмное место."), true);
    }

    /** Эффект открытия: гром, взрыв чернил и короткая темнота. */
    private static void burst(ServerWorld world, BlockPos pos, LivingEntity user) {
        // Белые звёзды взлетают вокруг места, где открылся фонтан.
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2 / 7;
            drawStar(world, user, pos.getX() + 0.5 + Math.cos(a) * 1.8, pos.getY() + 1.0 + (i % 3) * 0.9,
                    pos.getZ() + 0.5 + Math.sin(a) * 1.8, WHITE_STAR, 0.5);
        }
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.2;
        double z = pos.getZ() + 0.5;
        world.playSound(null, pos, FountainMod.OPEN_SOUND, SoundCategory.BLOCKS, 1.5f, 1f);
        world.spawnParticles(ParticleTypes.SQUID_INK, x, y, z, 150, 0.4, 0.2, 0.4, 0.35);
        world.spawnParticles(ParticleTypes.END_ROD, x, y, z, 80, 0.2, 0.2, 0.2, 0.3);

        // Обломки земли разлетаются от удара.
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, world.getBlockState(pos.down())),
                x, y, z, 120, 1.2, 0.3, 1.2, 0.25);
        // Кольцо синего огня разбегается по земле (count = 0: задаётся направление).
        for (int i = 0; i < 64; i++) {
            double angle = i * Math.PI * 2 / 64;
            world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z,
                    0, Math.cos(angle), 0.02, Math.sin(angle), 0.35);
        }
        // Электрические разряды.
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 1, z, 100, 0.5, 1.0, 0.5, 0.8);
        for (ServerPlayerEntity nearby : world.getPlayers()) {
            if (nearby.squaredDistanceTo(pos.toCenterPos()) < 16 * 16) {
                nearby.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 60, 0));
            }
        }
    }
}
