package net.modcrafters.minecraft.villagermarket.forge;

import net.modcrafters.minecraft.villagermarket.Constants;
import net.modcrafters.minecraft.villagermarket.gametest.MarketGameTests;
import net.modcrafters.minecraft.villagermarket.ModContent;
import net.modcrafters.minecraft.villagermarket.block.entity.MarketAutomatonBlockEntity;
import net.modcrafters.minecraft.villagermarket.block.entity.RedstoneMode;
import net.modcrafters.minecraft.villagermarket.gametest.ForgeTestPlayer;
import net.modcrafters.minecraft.villagermarket.menu.MachineSlots;
import net.modcrafters.minecraft.villagermarket.menu.MarketAutomatonMenu;
import net.modcrafters.minecraft.villagermarket.trade.TradeExecutor;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraftforge.gametest.GameTestHolder;

import java.util.Collection;

@GameTestHolder(Constants.MOD_ID)
public final class ForgeMarketGameTests {
    private static final BlockPos MACHINE = new BlockPos(4, 1, 4);

    private static Villager trader(GameTestHelper helper, MerchantOffer deal) {
        Villager trader = helper.spawn(EntityType.VILLAGER, 2, 2, 2);
        MerchantOffers offers = new MerchantOffers();
        offers.add(deal);
        trader.setOffers(offers);
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.LECTERN);
        trader.getBrain().setMemory(MemoryModuleType.JOB_SITE,
                GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(2, 1, 2))));
        return trader;
    }

    @GameTest(template = "wide")
    @PrefixGameTestTemplate(false)
    public static void overflowDropsAtPlayer(GameTestHelper helper) {
        Villager trader = trader(helper, new MerchantOffer(new ItemStack(Items.EMERALD), new ItemStack(Items.BREAD), 3, 1, 0));
        ServerPlayer player = ForgeTestPlayer.create(helper.getLevel());
        player.setPos(trader.getX() + 2, trader.getY(), trader.getZ());
        for (int i = 0; i < 36; i++) {
            player.getInventory().setItem(i, new ItemStack(Items.EMERALD, 64));
        }
        var result = TradeExecutor.execute(player, trader.blockPosition(), trader.getId(), 0, 1);
        helper.assertTrue(result.performed() == 1 && player.getInventory().getItem(0).getCount() == 63, "wrong payment");
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(1),
                item -> item.getItem().is(Items.BREAD));
        helper.assertTrue(drops.size() == 1 && drops.get(0).getItem().getCount() == 1, "lost or duplicated overflow");
        helper.succeed();
    }

    @GameTest(template = "wide")
    @PrefixGameTestTemplate(false)
    public static void automatonRoundTrip(GameTestHelper helper) {
        helper.setBlock(MACHINE, ModContent.automatonBlock());
        BlockPos pos = helper.absolutePos(MACHINE);
        var level = helper.getLevel();
        var machine = (MarketAutomatonBlockEntity) level.getBlockEntity(pos);
        ItemStack book = new ItemStack(Items.BOOK).setHoverName(Component.literal("ledger"));
        MerchantOffer offer = new MerchantOffer(new ItemStack(Items.GOLD_INGOT, 2), book, new ItemStack(Items.PAPER, 2), 4, 1, 0);
        Villager owner = trader(helper, offer);
        helper.assertTrue(!MarketAutomatonMenu.scan(level, pos).isEmpty(), "village missing");
        helper.setBlock(MACHINE.above(), Blocks.LECTERN);
        helper.assertTrue(MarketAutomatonMenu.scan(level, pos).isEmpty(), "unclaimed site traded");
        owner.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), pos.above()));
        machine.arm(offer.getCostA(), book, offer.getResult());
        machine.setItem(MachineSlots.INPUT_A, new ItemStack(Items.GOLD_INGOT, 4));
        machine.setItem(MachineSlots.INPUT_B, book.copyWithCount(2));
        machine.setItem(MachineSlots.OUTPUT, new ItemStack(Items.PAPER, 63));
        machine.toggleSimilar();
        machine.cycleRedstone();
        var saved = machine.saveWithoutMetadata();
        machine.clearContent();
        machine.load(saved);
        helper.assertTrue(machine.similar() && machine.redstone() == RedstoneMode.POWERED, "settings lost");
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ForgeNetwork.write(buf, MarketAutomatonMenu.opening(level, pos));
            var data = ForgeNetwork.readAutomaton(buf);
            helper.assertTrue(data.offers().size() == 1 && data.offers().get(0).villagerId() == owner.getId(), "wrong owner");
            helper.assertTrue(data.similar() && data.redstone() == RedstoneMode.POWERED.ordinal()
                    && ItemStack.matches(data.costB(), book) && ItemStack.matches(data.offers().get(0).costB(), book)
                    && !buf.isReadable(), "menu opening lost NBT or settings");
        } finally {
            buf.release();
        }
        helper.setBlock(MACHINE.east(), Blocks.REDSTONE_BLOCK);
        MarketAutomatonBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
        helper.assertTrue(offer.getUses() == 0 && machine.getItem(0).getCount() == 4, "blocked output spent payment");
        machine.setItem(MachineSlots.OUTPUT, ItemStack.EMPTY);
        for (int tick = 0; tick <= MachineSlots.COOLDOWN; tick++) {
            MarketAutomatonBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            helper.assertTrue(offer.getUses() == (tick < MachineSlots.COOLDOWN ? 1 : 2), "incorrect cooldown");
        }
        helper.assertTrue(machine.getItem(0).isEmpty() && machine.getItem(1).isEmpty()
                && machine.getItem(2).getCount() == 4, "wrong slot counts");
        helper.setBlock(MACHINE.above(), Blocks.AIR);
        owner.getBrain().eraseMemory(MemoryModuleType.JOB_SITE);
        helper.assertTrue(MarketAutomatonMenu.scan(level, pos).stream().noneMatch(o -> o.villagerId() == owner.getId()), "stale owner");
        helper.succeed();
    }

    @GameTestGenerator
    public static Collection<TestFunction> generated() {
        return MarketGameTests.CASES.stream()
                .map(test -> new TestFunction(test.name(), Constants.MOD_ID + "." + test.name(), "villagermarket:wide",
                        100, 0L, true, test.body()))
                .toList();
    }
}
