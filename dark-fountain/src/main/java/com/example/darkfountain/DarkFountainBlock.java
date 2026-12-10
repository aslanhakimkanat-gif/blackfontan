package com.example.darkfountain;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DarkFountainBlock extends Block {
    private static final VoxelShape SHAPE = Block.createCuboidShape(1, 0, 1, 15, 2, 15);
    private static final int HEIGHT = 24;        // высота фонтана в блоках
    private static final double RADIUS = 10;     // радиус действия эффекта
    private static final int DELAY = 2;          // тиков между обновлениями
    private static final double RING_SIZE = 6;   // наибольший радиус кругов на потолке
    private static final DustParticleEffect WHITE = new DustParticleEffect(new Vector3f(1f, 1f, 1f), 1.2f);
    private static final DustParticleEffect PURPLE = new DustParticleEffect(new Vector3f(0.4f, 0.1f, 0.6f), 1.2f);

    private static final int RISE_TICKS = 40;    // за сколько тиков фонтан вырастает

    /** Когда появились фонтаны, которые ещё растут. */
    private final Map<GlobalPos, Long> born = new HashMap<>();
    /** Сколько тиков игрок уже сидит в фонтане (для входа в Тёмный мир). */
    private final Map<UUID, Integer> entering = new HashMap<>();
    private static final int ENTER_TICKS = 60; // 3 секунды
    /** Сколько секунд фонтан открыт: чем дольше, тем шире чёрная земля. */
    private final Map<GlobalPos, Integer> seconds = new HashMap<>();

    public DarkFountainBlock(Settings settings) {
        super(settings);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    /** ПКМ по фонтану пустой рукой: войти в Тёмный мир. */
    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }
        if (player instanceof ServerPlayerEntity sp && !world.getRegistryKey().equals(DarkWorld.KEY)) {
            DarkWorld.enter(sp);
        }
        return ActionResult.CONSUME;
    }

    @Override
    public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        if (!world.isClient) {
            born.put(GlobalPos.create(world.getRegistryKey(), pos.toImmutable()), world.getTime());
            world.scheduleBlockTick(pos, this, DELAY);
        }
    }

    @Override
    public void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        long time = world.getTime();

        // Ищем потолок: первый твёрдый блок над фонтаном.
        int height = 1;
        while (height < HEIGHT && world.getBlockState(pos.up(height))
                .getCollisionShape(world, pos.up(height)).isEmpty()) {
            height++;
        }
        boolean ceiling = height < HEIGHT;

        // Анимация роста: быстрый рывок вверх с замедлением в конце.
        GlobalPos key = GlobalPos.create(world.getRegistryKey(), pos.toImmutable());
        Long start = born.get(key);
        long age = start == null ? RISE_TICKS : time - start;
        if (age < 0 || age >= RISE_TICKS) {
            born.remove(key);
            age = RISE_TICKS;
        }
        double left = 1.0 - (double) age / RISE_TICKS;
        int visible = Math.max(1, (int) Math.ceil(height * (1.0 - left * left * left)));
        boolean grown = age >= RISE_TICKS;

        if (!grown) {
            // Всплеск на верхушке растущего столба и волна по земле.
            world.spawnParticles(ParticleTypes.SQUID_INK, x, pos.getY() + visible - 0.3, z,
                    20, 0.4, 0.1, 0.4, 0.12);
            world.spawnParticles(ParticleTypes.END_ROD, x, pos.getY() + visible - 0.3, z,
                    8, 0.2, 0.1, 0.2, 0.1);
            drawCircle(world, x, pos.getY() + 0.2, z, 0.5 + age * 0.2, WHITE);
        }

        // Чёрный столб. Под открытым небом расходится наверху, в потолок упирается.
        for (int h = 0; h < visible; h++) {
            double spread = ceiling || h < HEIGHT - 6 ? 0.18 : 0.18 + (h - (HEIGHT - 6)) * 0.35;
            world.spawnParticles(ParticleTypes.SQUID_INK, x, pos.getY() + h + 0.5, z,
                    4, spread, ceiling ? 0.15 : 0.3, spread, 0.01);
        }

        // Белые искры по спирали вокруг столба.
        for (int i = 0; i < 6; i++) {
            double h = (time * 0.3 + i * 4) % Math.max(0.5, visible - 0.5);
            double angle = time * 0.25 + i * Math.PI / 3;
            world.spawnParticles(ParticleTypes.END_ROD,
                    x + Math.cos(angle) * 0.8, pos.getY() + h, z + Math.sin(angle) * 0.8,
                    1, 0, 0, 0, 0);
        }

        if (ceiling && grown) {
            drawRings(world, x, pos.getY() + height - 0.1, z, time);
        }

        // Войти в Тёмный мир: встаньте в фонтан и держите Shift 3 секунды.
        if (!world.getRegistryKey().equals(DarkWorld.KEY)) {
            for (ServerPlayerEntity p : world.getPlayers()) {
                boolean inside = Math.abs(p.getX() - x) < 1.6 && Math.abs(p.getZ() - z) < 1.6
                        && p.getY() >= pos.getY() - 1.0 && p.getY() <= pos.getY() + 2.0;
                if (inside && p.isSneaking()) {
                    int held = entering.merge(p.getUuid(), DELAY, Integer::sum);
                    p.sendMessage(Text.literal("Тёмный мир: " + (held * 100 / ENTER_TICKS) + "%"), true);
                    world.spawnParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(),
                            3, 0.3, 0.8, 0.3, 0.05);
                    if (held >= ENTER_TICKS) {
                        entering.remove(p.getUuid());
                        DarkWorld.enter(p);
                    }
                } else {
                    entering.remove(p.getUuid());
                }
            }
        }

        // Три синих огонька кружат у основания.
        for (int i = 0; i < 3; i++) {
            double angle = -time * 0.12 + i * Math.PI * 2 / 3;
            world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    x + Math.cos(angle) * 1.8, pos.getY() + 0.5 + Math.sin(time * 0.1 + i) * 0.3,
                    z + Math.sin(angle) * 1.8, 1, 0, 0, 0, 0);
        }
        // Фиолетовые искры поднимаются из земли вокруг.
        world.spawnParticles(ParticleTypes.WITCH, x, pos.getY() + 0.2, z, 3, 2.0, 0.1, 2.0, 0);

        // Гул фонтана повторяется каждые 4 секунды (80 тиков).
        if (time % 80 < DELAY) {
            world.playSound(null, pos, FountainMod.LOOP_SOUND, SoundCategory.BLOCKS, 1f, 1f);
        }

        // Раз в секунду: свет гаснет, чёрная земля растёт.
        if (time % 20 < DELAY) {
            int secs = seconds.merge(key, 1, Integer::sum);
            if (secs % 2 == 0) {
                LightLeak.snuff(world, pos);
            }
            LightLeak.grow(world, pos, Math.min(9, 2 + secs / 12));
        }

        // Раз в секунду выдаём эффект игрокам рядом.
        if (time % 20 < DELAY) {
            for (ServerPlayerEntity player : world.getPlayers()) {
                if (player.squaredDistanceTo(pos.toCenterPos()) < RADIUS * RADIUS) {
                    player.addStatusEffect(new StatusEffectInstance(
                            FountainMod.darkWorld, 100, 0, true, false, true));
                }
            }
        }

        world.scheduleBlockTick(pos, this, DELAY);
    }

    /** Три круга расходятся по потолку один за другим. */
    private static void drawRings(ServerWorld world, double x, double y, double z, long time) {
        for (int ring = 0; ring < 3; ring++) {
            double radius = 0.5 + (time * 0.15 + ring * RING_SIZE / 3) % RING_SIZE;
            drawCircle(world, x, y, z, radius, ring == 1 ? PURPLE : WHITE);
        }
    }

    private static void drawCircle(ServerWorld world, double x, double y, double z,
                                   double radius, DustParticleEffect color) {
        int points = (int) (radius * 7) + 8;
        for (int i = 0; i < points; i++) {
            double angle = i * Math.PI * 2 / points;
            world.spawnParticles(color,
                    x + Math.cos(angle) * radius, y, z + Math.sin(angle) * radius,
                    1, 0, 0, 0, 0);
        }
    }
}
