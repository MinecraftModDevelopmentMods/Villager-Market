package net.modcrafters.minecraft.villagermarket.search;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class MarketSearch {
    private MarketSearch() {
    }

    public static boolean serves(ServerLevel level, BlockPos marketPos, Villager villager) {
        for (Villager member : village(level, marketPos)) {
            if (member == villager) {
                return true;
            }
        }
        return false;
    }

    public static List<Villager> village(ServerLevel level, BlockPos marketPos) {
        return new VillageIndex(level).members(level, marketPos);
    }

    public static List<Villager> forAutomaton(ServerLevel level, BlockPos pos) {
        return new VillageIndex(level).forMachine(level, pos);
    }

    // Share the village walk between ticking machines. Menus and manual trades always query fresh.
    // Only IDs and positions survive the tick, so the index cannot keep an unloaded level alive.
    private static final Map<ServerLevel, VillageIndex> AUTOMATA = new WeakHashMap<>();

    public static void invalidate(ServerLevel level) {
        AUTOMATA.remove(level);
    }

    public static List<Villager> forTrade(ServerLevel level, BlockPos pos) {
        VillageIndex index = AUTOMATA.get(level);
        if (index == null || index.tick != level.getGameTime()) {
            index = new VillageIndex(level);
            AUTOMATA.put(level, index);
        }
        return index.forMachine(level, pos);
    }

    private static final class VillageIndex {
        private final long tick;
        private final Set<Section> centers = new HashSet<>();
        private final List<Tie> ties = new ArrayList<>();
        private final Map<BlockPos, Integer> owners = new HashMap<>();
        private final Map<Section, List<Integer>> villages = new HashMap<>();

        VillageIndex(ServerLevel level) {
            tick = level.getGameTime();
            for (Villager villager : level.getEntities(EntityTypes.VILLAGER, Villager::isAlive)) {
                remember(level, villager, MemoryModuleType.HOME);
                remember(level, villager, MemoryModuleType.MEETING_POINT);
                remember(level, villager, MemoryModuleType.JOB_SITE);
            }
        }

        private void remember(Level level, Villager villager, MemoryModuleType<GlobalPos> memory) {
            villager.getBrain().getMemory(memory).ifPresent(global -> {
                if (!global.dimension().equals(level.dimension())) {
                    return;
                }
                BlockPos place = global.pos();
                Section section = Section.of(place.getX(), place.getY(), place.getZ());
                centers.add(section);
                ties.add(new Tie(villager.getId(), section));
                if (memory == MemoryModuleType.JOB_SITE) {
                    owners.putIfAbsent(place, villager.getId());
                }
            });
        }

        List<Villager> forMachine(ServerLevel level, BlockPos pos) {
            int height = JobSites.height(level, pos);
            if (height == 0) {
                return members(level, pos);
            }
            BlockPos above = pos.above(height);
            Integer id = owners.get(above);
            GlobalPos site = GlobalPos.of(level.dimension(), above);
            if (id != null && level.getEntity(id) instanceof Villager owner && owner.isAlive()
                    && owner.getBrain().getMemory(MemoryModuleType.JOB_SITE).filter(site::equals).isPresent()
                    && !owner.getOffers().isEmpty()) {
                return List.of(owner);
            }
            return List.of();
        }

        List<Villager> members(ServerLevel level, BlockPos pos) {
            Section origin = Section.of(pos.getX(), pos.getY(), pos.getZ());
            List<Villager> members = new ArrayList<>();
            for (int id : villages.computeIfAbsent(origin, this::findMembers)) {
                if (level.getEntity(id) instanceof Villager villager && villager.isAlive() && !villager.getOffers().isEmpty()) {
                    members.add(villager);
                }
            }
            return members;
        }

        private List<Integer> findMembers(Section origin) {
            Set<Section> reached = VillageSections.reached(origin, centers);
            Set<Integer> members = new LinkedHashSet<>();
            for (Tie tie : ties) {
                if (reached.contains(tie.section)) {
                    members.add(tie.id);
                }
            }
            return List.copyOf(members);
        }
    }

    private record Tie(int id, Section section) {
    }
}
