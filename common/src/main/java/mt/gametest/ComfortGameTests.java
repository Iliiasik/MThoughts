package mt.gametest;

import mt.config.MidnightThoughtsConfig;
import mt.gametest.TestContext.Bed;
import mt.gametest.TestContext.Decor;
import mt.network.packet.ComfortInfoPacket;
import mt.network.packet.PlayerSleepStatePacket;
import mt.network.packet.RequestComfortPacket;
import mt.server.ComfortCalculator;
import mt.server.MTServer;
import mt.server.WellRestedEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Map;

@SuppressWarnings("resource")
final class ComfortGameTests {

    private static final String ID = "comfort";

    private ComfortGameTests() {}

    static void register(List<TestCatalog.Category> categories, List<GameTestCase> cases) {
        categories.add(new TestCatalog.Category(ID, "Comfort", List.of(
                "comfort is measured around the bed the player lies in, never around the player",
                "the scan radius from the config is honoured, including 0 and the cap of 8",
                "every tag uses its own configured weight and counts once however many blocks it has",
                "cosy and unsettling blocks add up, switching beds always uses the new bed, a nightmare is cleared by the morning",
                "a blocked bed refuses sleep, the cached value lives 5 seconds and is dropped on leave or reload",
                "the comfort, nightmare and sleep block switches and thresholds work on their own",
                "the comfort event from the API can change the final value",
                "the scan reaches up and down as far as it reaches sideways",
                "the bed tooltip shows the configured weights, the nightmare and blocked flags and the raw comfort",
                "a tooltip request is answered only to the player who asked",
                "asking for comfort inside the comfort event never loops",
                "comfort is fixed when the player lies down, changing the room during the night changes nothing",
                "the bed tooltip answers only for a bed in reach, for either half, and scans at most four times a second",
                "a block that is only tagged as a bed and has no bed halves still gets a tooltip without errors")));

        cases.add(new GameTestCase(ID, "measured_around_the_bed", "Comfort is measured around the bed, not the player", 200, ctx -> {
            ctx.config().getComfort().scanRadius = 2;
            Bed bed = ctx.bed(10, 10);
            ctx.place(bed.head().offset(-1, 0, 1), Blocks.GLOWSTONE);
            MockPlayer player = ctx.joinAt("Sleeper", bed);
            ctx.place(ctx.at(13, 1, 10), Blocks.SKELETON_SKULL);
            ctx.night();
            ctx.then(() -> {
                ctx.equal(1, ctx.comfortAt(player, bed), "comfort around the bed");
                ctx.sleepOrFail(player, bed);
            }).idle(2).then(() -> ctx.equal(1, ctx.sessionComfort(player), "comfort kept for the night"));
        }));

        cases.add(new GameTestCase(ID, "radius_edge", "A block on the radius edge counts, one step further does not", 100, ctx -> {
            ctx.config().getComfort().scanRadius = 3;
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Measurer", bed);
            ctx.then(() -> {
                ctx.place(bed.head().offset(-3, 0, 0), Blocks.GLOWSTONE);
                ctx.equal(1, ctx.comfortAt(player, bed), "comfort with a lamp 3 blocks away");
                ctx.clear(bed.head().offset(-3, 0, 0));
                ctx.place(bed.head().offset(-4, 0, 0), Blocks.GLOWSTONE);
                ctx.equal(0, ctx.comfortAt(player, bed), "comfort with a lamp 4 blocks away");
            });
        }));

        cases.add(new GameTestCase(ID, "radius_zero", "Radius 0 looks only at the bed itself", 100, ctx -> {
            ctx.config().getComfort().scanRadius = 0;
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Measurer", bed);
            ctx.place(bed.head().offset(-1, 0, 0), Blocks.GLOWSTONE);
            ctx.then(() -> ctx.equal(0, ctx.comfortAt(player, bed), "comfort with radius 0"));
        }));

        cases.add(new GameTestCase(ID, "radius_capped_at_eight", "The radius is capped at 8 blocks", 100, ctx -> {
            ctx.config().getComfort().scanRadius = 20;
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Measurer", bed);
            ctx.then(() -> {
                ctx.place(bed.head().offset(8, 0, 0), Blocks.GLOWSTONE);
                ctx.equal(1, ctx.comfortAt(player, bed), "comfort with a lamp 8 blocks away");
                ctx.clear(bed.head().offset(8, 0, 0));
                ctx.place(bed.head().offset(9, 0, 0), Blocks.GLOWSTONE);
                ctx.equal(0, ctx.comfortAt(player, bed), "comfort with a lamp 9 blocks away");
            });
        }));

        cases.add(new GameTestCase(ID, "bed_tooltip", "The bed tooltip reports the bed in reach", 100, ctx -> {
            ctx.config().getComfort().scanRadius = 2;
            Bed bed = ctx.bed(10, 10);
            ctx.place(bed.head().offset(-1, 0, 1), Blocks.GLOWSTONE);
            MockPlayer player = ctx.joinAt("Inspector", bed);
            ctx.then(() -> {
                ComfortInfoPacket info = ctx.notNull(ComfortCalculator.inspect(player.get(), bed.foot()), "the answer for the foot of the bed");
                ctx.equal(1, info.total(), "comfort in the tooltip");
                ctx.check(info.has(0), "lighting is found");
                ctx.check(ComfortCalculator.inspect(player.get(), bed.foot()) == info, "the same bed asked again right away gets the remembered answer");
                ctx.check(ComfortCalculator.inspect(player.get(), bed.head()) == null, "another position right away is not scanned");
            }).idle(6).then(() -> ctx.check(ComfortCalculator.inspect(player.get(), bed.head().offset(-1, 0, 1)) == null,
                    "a lamp is not a bed")).idle(11).then(() -> {
                        ctx.check(ComfortCalculator.inspect(player.get(), bed.head().offset(30, 0, 0)) == null, "a far block gets no answer");
                        player.moveTo(ctx.level(), bed.head().offset(12, 0, 0));
                    }).idle(11).then(() -> {
                        ctx.check(ComfortCalculator.inspect(player.get(), bed.head()) == null, "a bed out of reach gets no answer");
                        ctx.config().getComfort().enabled = false;
                    }).idle(11).then(() -> ctx.check(ComfortCalculator.inspect(player.get(), bed.head()) == null,
                            "no answer while comfort is off"));
        }));

        cases.add(new GameTestCase(ID, "tagged_bed_without_halves", "A block tagged as a bed without bed halves works", 100, ctx -> {
            ctx.config().getComfort().scanRadius = 2;
            MockPlayer player = ctx.join("Inspector");
            BlockPos cot = ctx.at(10, 1, 6);
            ctx.then(() -> {
                ctx.place(cot, Blocks.HAY_BLOCK);
                ctx.place(cot.offset(1, 0, 0), Blocks.GLOWSTONE);
                ctx.check(ComfortCalculator.inspect(player.get(), cot) == null, "an untagged block is not a bed");
            }).idle(11).then(() -> {
                TestDataPack.install(ctx.server(), Map.of("minecraft:beds", TestDataPack.tag(false, "minecraft:hay_block")));
                ctx.check(ComfortCalculator.bedOrigin(ctx.level().getBlockState(cot), cot) != null, "the tag makes it a bed");
                ComfortInfoPacket info = ctx.notNull(ComfortCalculator.inspect(player.get(), cot), "the answer for the tagged block");
                ctx.equal(1, info.total(), "comfort measured around the tagged block");
                TestDataPack.uninstall(ctx.server());
            });
        }));

        cases.add(new GameTestCase(ID, "vertical_radius", "The scan reaches up as far as it reaches sideways", 100, ctx -> {
            ctx.config().getComfort().scanRadius = 3;
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Measurer", bed);
            ctx.then(() -> {
                ctx.place(bed.head().above(3), Blocks.GLOWSTONE);
                ctx.equal(1, ctx.comfortAt(player, bed), "comfort with a lamp 3 blocks above");
                ctx.clear(bed.head().above(3));
                ctx.place(bed.head().above(4), Blocks.GLOWSTONE);
                ctx.equal(0, ctx.comfortAt(player, bed), "comfort with a lamp 4 blocks above");
            });
        }));

        cases.add(new GameTestCase(ID, "weights_per_tag", "Every tag uses its own configured weight", 100, ctx -> {
            MidnightThoughtsConfig.ComfortWeights weights = ctx.config().getComfort().weights;
            weights.lighting = 2;
            weights.carpet = 3;
            weights.furniture = 4;
            weights.decoration = 5;
            weights.structure = 6;
            weights.macabre = -2;
            weights.hostile = -3;
            weights.dark = -4;
            int[] expected = {2, 3, 4, 5, 6, -2, -3, -4};
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Measurer", bed);
            ctx.then(() -> {
                Decor[] decor = Decor.values();
                for (int i = 0; i < decor.length; i++) {
                    ctx.undecorate(bed);
                    ctx.decorate(bed, 0, decor[i]);
                    ctx.equal(expected[i], ctx.comfortAt(player, bed), "comfort with only " + decor[i]);
                }
            });
        }));

        cases.add(new GameTestCase(ID, "a_tag_counts_once", "A tag counts once however many blocks it has", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Measurer", bed);
            ctx.decorate(bed, Decor.LIGHTING, Decor.LIGHTING, Decor.LIGHTING, Decor.LIGHTING, Decor.LIGHTING);
            ctx.then(() -> ctx.equal(1, ctx.comfortAt(player, bed), "comfort with five lamps"));
        }));

        cases.add(new GameTestCase(ID, "cosy_and_unsettling_add_up", "Cosy and unsettling blocks add up", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Measurer", bed);
            ctx.then(() -> {
                ctx.decorate(bed, Decor.LIGHTING, Decor.CARPET, Decor.FURNITURE, Decor.MACABRE, Decor.HOSTILE);
                ctx.equal(1, ctx.comfortAt(player, bed), "three cosy and two unsettling tags");
                ctx.undecorate(bed);
                ctx.decorate(bed, Decor.values());
                ctx.equal(2, ctx.comfortAt(player, bed), "all eight tags");
            });
        }));

        cases.add(new GameTestCase(ID, "switch_to_a_nightmare_bed", "Getting up and lying in a nightmare bed uses the new bed", 200, ctx -> {
            Bed cosy = ctx.bed(4, 10);
            Bed scary = ctx.bed(16, 10);
            ctx.decorate(cosy, Decor.LIGHTING, Decor.CARPET, Decor.FURNITURE, Decor.DECORATION, Decor.STRUCTURE);
            ctx.decorate(scary, Decor.MACABRE);
            MockPlayer player = ctx.joinAt("Restless", cosy);
            ctx.night();
            ctx.then(() -> ctx.sleepOrFail(player, cosy))
                    .idle(2)
                    .then(() -> {
                        ctx.equal(5, ctx.sessionComfort(player), "comfort in the cosy bed");
                        ctx.check(!ctx.lastSent(player, PlayerSleepStatePacket.class).nightmareMode(), "the cosy bed must not show a nightmare");
                        ctx.getUp(player);
                        ctx.sleepOrFail(player, scary);
                    })
                    .idle(2)
                    .then(() -> {
                        ctx.equal(-1, ctx.sessionComfort(player), "comfort in the nightmare bed");
                        ctx.check(ctx.lastSent(player, PlayerSleepStatePacket.class).nightmareMode(), "the nightmare bed must show a nightmare");
                    });
        }));

        cases.add(new GameTestCase(ID, "nightmare_state_sent_on_lying_down", "The new bed's nightmare state reaches the client the moment the player lies down", 200, ctx -> {
            Bed cosy = ctx.bed(4, 10);
            Bed scary = ctx.bed(16, 10);
            ctx.decorate(cosy, Decor.LIGHTING, Decor.CARPET, Decor.FURNITURE, Decor.DECORATION, Decor.STRUCTURE);
            ctx.decorate(scary, Decor.MACABRE);
            MockPlayer player = ctx.joinAt("Jumper", cosy);
            ctx.night();
            ctx.then(() -> ctx.sleepOrFail(player, cosy))
                    .idle(2)
                    .then(() -> {
                        ctx.getUp(player);
                        ctx.sleepOrFail(player, scary);
                        ctx.check(ctx.lastSent(player, PlayerSleepStatePacket.class).nightmareMode(), "the nightmare was not sent when lying in the nightmare bed");
                    })
                    .idle(2)
                    .then(() -> {
                        ctx.getUp(player);
                        ctx.sleepOrFail(player, cosy);
                        ctx.check(!ctx.lastSent(player, PlayerSleepStatePacket.class).nightmareMode(), "the old nightmare stayed when lying in the cosy bed");
                    });
        }));

        cases.add(new GameTestCase(ID, "nightmare_cleared_in_the_morning", "A nightmare that ended without sleeping through is cleared by the morning", 200, ctx -> {
            Bed scary = ctx.bed(16, 10);
            ctx.decorate(scary, Decor.MACABRE);
            MockPlayer player = ctx.joinAt("Woken", scary);
            ctx.night();
            ctx.then(() -> ctx.sleepOrFail(player, scary))
                    .idle(2)
                    .then(() -> {
                        ctx.check(ctx.lastSent(player, PlayerSleepStatePacket.class).nightmareMode(), "the nightmare was not sent");
                        ctx.getUp(player);
                        ctx.day();
                    })
                    .idle(4)
                    .then(() -> {
                        ctx.check(!WellRestedEffect.hasEffect(player.get()), "getting up early still gave Well Rested");
                        ctx.check(!ctx.lastSent(player, PlayerSleepStatePacket.class).nightmareMode(), "the nightmare stayed after the morning");
                    });
        }));

        cases.add(new GameTestCase(ID, "switch_to_a_blocked_bed", "Getting up and trying a blocked bed refuses sleep", 200, ctx -> {
            Bed cosy = ctx.bed(4, 10);
            Bed blocked = ctx.bed(16, 10);
            ctx.decorate(cosy, Decor.LIGHTING, Decor.CARPET);
            ctx.decorate(blocked, Decor.MACABRE, Decor.HOSTILE);
            MockPlayer player = ctx.joinAt("Restless", cosy);
            ctx.night();
            ctx.then(() -> ctx.sleepOrFail(player, cosy))
                    .idle(2)
                    .then(() -> {
                        ctx.getUp(player);
                        player.forgetActionBar();
                        ctx.check(ctx.sleep(player, blocked).left().isPresent(), "the blocked bed accepted the player");
                    })
                    .idle(1)
                    .then(() -> {
                        ctx.check(!player.get().isSleeping(), "the player is asleep in a blocked bed");
                        ctx.check(player.sawActionBar("midnightthoughts.sleep.nightmare_blocked"), "the player was not told why");
                    });
        }));

        cases.add(new GameTestCase(ID, "fixed_when_decor_removed", "Removing decor after lying down keeps the comfort of bedtime", 600, ctx -> {
            Bed bed = ctx.bed(10, 10);
            ctx.decorate(bed, Decor.LIGHTING, Decor.CARPET, Decor.FURNITURE);
            MockPlayer player = ctx.joinAt("Sleeper", bed);
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .idle(2)
                    .then(() -> {
                        ctx.undecorate(bed);
                        ctx.equal(0, ctx.comfortAt(player, bed), "comfort of the emptied room");
                    })
                    .sleepThroughTheNight("the night to pass", player)
                    .then(() -> ctx.equal(3, WellRestedEffect.getLevel(player.get()), "Well Rested level in the morning"));
        }));

        cases.add(new GameTestCase(ID, "fixed_when_decor_added", "Adding decor after lying down does not raise the comfort", 600, ctx -> {
            Bed bed = ctx.bed(10, 10);
            ctx.decorate(bed, Decor.LIGHTING);
            MockPlayer player = ctx.joinAt("Sleeper", bed);
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .idle(2)
                    .then(() -> {
                        ctx.decorate(bed, Decor.LIGHTING, Decor.CARPET, Decor.FURNITURE, Decor.DECORATION, Decor.STRUCTURE);
                        ctx.equal(5, ctx.comfortAt(player, bed), "comfort of the decorated room");
                    })
                    .sleepThroughTheNight("the night to pass", player)
                    .then(() -> ctx.equal(1, WellRestedEffect.getLevel(player.get()), "Well Rested level in the morning"));
        }));

        cases.add(new GameTestCase(ID, "cache_lives_five_seconds", "A cached blocked bed stays blocked for 5 seconds", 300, ctx -> {
            Bed bed = ctx.bed(10, 10);
            ctx.decorate(bed, Decor.MACABRE, Decor.HOSTILE);
            MockPlayer player = ctx.joinAt("Impatient", bed);
            ctx.night();
            ctx.then(() -> {
                ComfortCalculator.invalidateCache(player.get());
                ctx.check(ctx.sleep(player, bed).left().isPresent(), "the blocked bed accepted the player");
                ctx.undecorate(bed);
            }).idle(20).then(() -> ctx.check(ctx.sleep(player, bed).left().isPresent(),
                    "the cached answer was dropped before 5 seconds"))
                    .idle(90)
                    .then(() -> ctx.check(ctx.sleep(player, bed).right().isPresent(),
                            "the bed is still blocked after the cache expired"));
        }));

        cases.add(new GameTestCase(ID, "cache_dropped_on_leave", "Leaving the game drops the cached comfort", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            ctx.decorate(bed, Decor.MACABRE);
            MockPlayer[] player = {ctx.joinAt("Leaver", bed)};
            ctx.then(() -> {
                ComfortCalculator.invalidateCache(player[0].get());
                ctx.equal(-1, ComfortCalculator.calculateComfortLevel(player[0].get(), bed.head()), "comfort before leaving");
                ctx.undecorate(bed);
                player[0] = ctx.rejoin(player[0], bed.standingSpot());
                ctx.equal(0, ComfortCalculator.calculateComfortLevel(player[0].get(), bed.head()), "comfort after coming back");
            });
        }));

        cases.add(new GameTestCase(ID, "cache_dropped_on_reload", "Reloading the config drops the cached comfort", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            ctx.decorate(bed, Decor.MACABRE);
            MockPlayer player = ctx.joinAt("Admin", bed);
            ctx.then(() -> {
                ComfortCalculator.invalidateCache(player.get());
                ctx.equal(-1, ComfortCalculator.calculateComfortLevel(player.get(), bed.head()), "comfort before the reload");
                ctx.undecorate(bed);
                ctx.equal(-1, ComfortCalculator.calculateComfortLevel(player.get(), bed.head()), "comfort is not cached");
                ctx.check(ctx.op("midnightthoughts reload config").result() > 0, "the reload command failed");
                ctx.equal(0, ComfortCalculator.calculateComfortLevel(player.get(), bed.head()), "comfort after the reload");
            });
        }));

        cases.add(new GameTestCase(ID, "comfort_switched_off", "Switching comfort off gives 0 and never blocks a bed", 100, ctx -> {
            ctx.config().getComfort().enabled = false;
            Bed bed = ctx.bed(10, 10);
            ctx.decorate(bed, Decor.MACABRE, Decor.HOSTILE, Decor.DARK);
            MockPlayer player = ctx.joinAt("Unbothered", bed);
            ctx.night();
            ctx.then(() -> {
                ctx.equal(0, ctx.comfortAt(player, bed), "comfort while switched off");
                ctx.sleepOrFail(player, bed);
            });
        }));

        cases.add(new GameTestCase(ID, "switches_work_alone", "Nightmares and sleep blocking switch off on their own", 200, ctx -> {
            Bed bed = ctx.bed(10, 10);
            ctx.decorate(bed, Decor.MACABRE, Decor.HOSTILE, Decor.DARK);
            MockPlayer player = ctx.joinAt("Switcher", bed);
            ctx.night();
            ctx.then(() -> {
                ctx.config().getComfort().nightmareEnabled = false;
                ctx.check(!ComfortCalculator.isNightmare(-5), "nightmares still happen while switched off");
                ctx.config().getComfort().nightmareEnabled = true;
                ctx.check(ComfortCalculator.isNightmare(-5), "nightmares do not happen while switched on");
                ComfortCalculator.invalidateCache(player.get());
                ctx.check(ctx.sleep(player, bed).left().isPresent(), "the bed is not blocked while blocking is on");
                ctx.config().getComfort().sleepBlockEnabled = false;
                ctx.sleepOrFail(player, bed);
            });
        }));

        cases.add(new GameTestCase(ID, "thresholds_are_inclusive", "Nightmare and block thresholds trigger exactly at the value", 200, ctx -> {
            Bed nightmare = ctx.bed(4, 10);
            Bed blocked = ctx.bed(16, 10);
            ctx.decorate(nightmare, Decor.MACABRE);
            ctx.decorate(blocked, Decor.MACABRE, Decor.HOSTILE);
            MockPlayer first = ctx.joinAt("First", nightmare);
            MockPlayer second = ctx.joinAt("Second", blocked);
            ctx.night();
            ctx.then(() -> {
                ctx.check(ComfortCalculator.isNightmare(-1), "comfort -1 must be a nightmare");
                ctx.check(!ComfortCalculator.isNightmare(0), "comfort 0 must not be a nightmare");
                ctx.sleepOrFail(first, nightmare);
                ctx.check(ctx.sleep(second, blocked).left().isPresent(), "comfort -2 must block the bed");
                ctx.config().getComfort().nightmareThreshold = 1;
                ctx.check(ComfortCalculator.isNightmare(1), "comfort 1 must be a nightmare with threshold 1");
                ctx.check(!ComfortCalculator.isNightmare(2), "comfort 2 must not be a nightmare with threshold 1");
            });
        }));

        cases.add(new GameTestCase(ID, "api_event_changes_comfort", "The comfort event from the API can change the result", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Modded", bed);
            ctx.then(() -> {
                ApiEventLog.setComfortBonus(3);
                ctx.equal(3, ctx.comfortAt(player, bed), "comfort after the event added 3");
                ctx.equal(3, ComfortCalculator.calculateComfortLevel(player.get(), bed.head()), "comfort asked again while cached");
                List<ApiEventLog.Entry> events = ApiEventLog.of("comfort", player.uuid());
                ctx.equal(1, events.size(), "comfort events fired");
                ctx.equal(3, events.getFirst().value(), "comfort seen by the listener");
            });
        }));

        registerDataPacks(categories, cases);

        cases.add(new GameTestCase(ID, "tooltip_flags", "The bed tooltip reports weights, nightmares and blocked sleep", 100, ctx -> {
            ctx.config().getComfort().weights.lighting = 3;
            Bed calm = ctx.bed(4, 10);
            ctx.place(calm.head().offset(-1, 0, 1), Blocks.GLOWSTONE);
            Bed cursed = ctx.bed(16, 10);
            ctx.decorate(cursed, Decor.MACABRE, Decor.HOSTILE, Decor.DARK);
            MockPlayer player = ctx.joinAt("Reader", calm);
            ctx.then(() -> {
                ComfortInfoPacket info = ctx.notNull(ComfortCalculator.inspect(player.get(), calm.head()), "the answer for the calm bed");
                ctx.equal(3, info.total(), "comfort with a heavier light");
                ctx.equal(3, info.weights().getFirst(), "lighting weight in the tooltip");
                ctx.check(!info.nightmare() && !info.sleepBlocked(), "the calm bed is marked as a bad bed");
                ctx.walkTo(player, cursed);
            }).idle(6).then(() -> {
                ComfortInfoPacket info = ctx.notNull(ComfortCalculator.inspect(player.get(), cursed.head()), "the answer for the cursed bed");
                ctx.equal(-3, info.total(), "comfort of the cursed bed");
                ctx.check(info.nightmare(), "the cursed bed is not marked as a nightmare");
                ctx.check(info.sleepBlocked(), "the cursed bed is not marked as blocked");
                ctx.check(!info.has(0), "lighting found around the cursed bed");
            });
        }));

        cases.add(new GameTestCase(ID, "tooltip_raw_comfort", "The bed tooltip shows comfort before other mods change it", 100, ctx -> {
            ctx.config().getComfort().scanRadius = 2;
            Bed bed = ctx.bed(10, 10);
            ctx.place(bed.head().offset(-1, 0, 1), Blocks.GLOWSTONE);
            MockPlayer player = ctx.joinAt("Raw", bed);
            ctx.then(() -> {
                ApiEventLog.setComfortBonus(2);
                ComfortInfoPacket info = ctx.notNull(ComfortCalculator.inspect(player.get(), bed.head()), "the answer for the bed");
                ctx.equal(1, info.total(), "comfort in the tooltip");
                ctx.equal(3, ctx.comfortAt(player, bed), "comfort used for sleep");
            });
        }));

        cases.add(new GameTestCase(ID, "tooltip_answers_the_asker", "A tooltip request is answered only to the player who asked", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            MockPlayer asker = ctx.joinAt("Asker", bed);
            MockPlayer other = ctx.join("Other");
            ctx.then(() -> {
                int before = ctx.sent(other, ComfortInfoPacket.class).size();
                MTServer.inspectComfort(asker.get(), new RequestComfortPacket(bed.foot()));
                ctx.equal(bed.foot(), ctx.lastSent(asker, ComfortInfoPacket.class).pos(), "position in the answer");
                ctx.equal(before, ctx.sent(other, ComfortInfoPacket.class).size(), "answers the other player got");
            }).idle(6).then(() -> {
                int before = ctx.sent(asker, ComfortInfoPacket.class).size();
                MTServer.inspectComfort(asker.get(), new RequestComfortPacket(bed.head().offset(0, 2, 0)));
                ctx.equal(before, ctx.sent(asker, ComfortInfoPacket.class).size(), "answers for a block that is not a bed");
            });
        }));

        cases.add(new GameTestCase(ID, "comfort_asked_inside_event", "Asking for comfort inside the comfort event never loops", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            ctx.decorate(bed, Decor.LIGHTING);
            MockPlayer player = ctx.joinAt("Curious", bed);
            ctx.then(() -> {
                ApiEventLog.setAskComfortInside(true);
                ctx.equal(1, ctx.comfortAt(player, bed), "comfort with a question inside the event");
                int inner = ApiEventLog.of("comfort_inner", player.uuid()).size();
                ctx.check(inner >= 1 && inner <= 2, "questions asked inside the event: " + inner);
            });
        }));
    }

    private static void registerDataPacks(List<TestCatalog.Category> categories, List<GameTestCase> cases) {
        String id = "comfort_tags";
        categories.add(new TestCatalog.Category(id, "Comfort tags from data packs", List.of(
                "blocks a data pack adds to the cosy and unsettling tags count with the weight of their tag",
                "a data pack can replace a comfort tag, so the built-in blocks of that tag stop counting",
                "blocks added to the tag names used before 1.7.3 still count",
                "removing the data pack restores the built-in tags")));

        cases.add(new GameTestCase(id, "added_blocks_count", "Blocks added by a data pack count for comfort", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Builder", bed);
            ctx.then(() -> {
                ctx.place(bed.head().offset(-1, 0, 1), Blocks.GOLD_BLOCK);
                ctx.place(bed.head().offset(1, 0, 1), Blocks.DIAMOND_BLOCK);
                ctx.equal(0, ctx.comfortAt(player, bed), "comfort before the data pack");
                TestDataPack.install(ctx.server(), Map.of(
                        "comfort_lighting", TestDataPack.tag(false, "minecraft:gold_block"),
                        "comfort_dark", TestDataPack.tag(false, "minecraft:diamond_block")));
                ctx.equal(0, ctx.comfortAt(player, bed), "a cosy and an unsettling block from the data pack");
                ctx.clear(bed.head().offset(1, 0, 1));
                ctx.equal(1, ctx.comfortAt(player, bed), "the gold block in the lighting tag");
                ctx.config().getComfort().weights.lighting = 3;
                ctx.equal(3, ctx.comfortAt(player, bed), "the gold block with lighting weight 3");
                ctx.place(bed.head().offset(-2, 0, 1), Blocks.GLOWSTONE);
                ctx.equal(3, ctx.comfortAt(player, bed), "the built-in lamp next to the added block");
                TestDataPack.uninstall(ctx.server());
                ctx.clear(bed.head().offset(-2, 0, 1));
                ctx.equal(0, ctx.comfortAt(player, bed), "the gold block after the data pack was removed");
            });
        }));

        cases.add(new GameTestCase(id, "old_tag_names", "Blocks added to the tag names used before 1.7.3 still count", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Builder", bed);
            ctx.then(() -> {
                ctx.config().getComfort().weights.macabre = -1;
                ctx.config().getComfort().weights.hostile = -2;
                ctx.config().getComfort().weights.dark = -4;
                ctx.place(bed.head().offset(-1, 0, 1), Blocks.GOLD_BLOCK);
                ctx.place(bed.head().offset(1, 0, 1), Blocks.DIAMOND_BLOCK);
                ctx.place(bed.head().offset(-2, 0, 1), Blocks.EMERALD_BLOCK);
                ctx.equal(0, ctx.comfortAt(player, bed), "comfort before the data pack");
                TestDataPack.install(ctx.server(), Map.of(
                        "comfort_negative_macabre", TestDataPack.tag(false, "minecraft:gold_block"),
                        "comfort_negative_hostile", TestDataPack.tag(false, "minecraft:diamond_block"),
                        "comfort_negative_dark", TestDataPack.tag(false, "minecraft:emerald_block")));
                ctx.equal(-7, ctx.comfortAt(player, bed), "one block from each old tag");
                ctx.clear(bed.head().offset(-1, 0, 1));
                ctx.equal(-6, ctx.comfortAt(player, bed), "the hostile and the dark block");
                ctx.clear(bed.head().offset(1, 0, 1));
                ctx.equal(-4, ctx.comfortAt(player, bed), "the dark block alone");
                ctx.clear(bed.head().offset(-2, 0, 1));
                ctx.place(bed.head().offset(1, 0, 1), Blocks.OBSIDIAN);
                ctx.equal(-4, ctx.comfortAt(player, bed), "a built-in dark block next to the data pack");
                TestDataPack.uninstall(ctx.server());
            });
        }));

        cases.add(new GameTestCase(id, "replaced_tag", "A data pack can replace a comfort tag", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Builder", bed);
            ctx.then(() -> {
                ctx.decorate(bed, Decor.LIGHTING);
                ctx.equal(1, ctx.comfortAt(player, bed), "the built-in lamp before the data pack");
                TestDataPack.install(ctx.server(), Map.of(
                        "comfort_lighting", TestDataPack.tag(true, "minecraft:gold_block")));
                ctx.equal(0, ctx.comfortAt(player, bed), "the built-in lamp after the tag was replaced");
                ctx.place(bed.head().offset(1, 0, 1), Blocks.GOLD_BLOCK);
                ctx.equal(1, ctx.comfortAt(player, bed), "the gold block from the replaced tag");
                TestDataPack.uninstall(ctx.server());
                ctx.equal(1, ctx.comfortAt(player, bed), "the built-in lamp after the data pack was removed");
            });
        }));
    }
}
