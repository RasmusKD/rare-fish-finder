package com.rasmus.rarefishfinder.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.rasmus.rarefishfinder.client.RareFishFinderClient;
import com.rasmus.rarefishfinder.client.Toasts;
import com.rasmus.rarefishfinder.collection.FishCollection;
import com.rasmus.rarefishfinder.config.TropicalFishConfig;
import com.rasmus.rarefishfinder.gui.CollectionScreen;
import com.rasmus.rarefishfinder.gui.NewCatchToast;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.item.DyeColor;

/**
 * Headless checks of the catch toasts and of editing the collection, in a
 * fresh singleplayer world. With Fancy Toasts on the classpath
 * (-PfancyToastsTest=...) it also checks what Fancy Toasts shows for our
 * catches. Uses only API that predates the fixes, so the same test runs red
 * on the unfixed code.
 */
public class RareFishFinderClientGameTest implements FabricClientGameTest {

    private static final TropicalFish.Pattern[] PATTERNS = TropicalFish.Pattern.values();
    private static final DyeColor[] COLORS = DyeColor.values();

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(20);
            List<String> failures = new ArrayList<>();
            run(context, failures, "rareFirstCatchPlaysFanfare", () -> rareFirstCatchPlaysFanfare());
            run(context, failures, "rightClickTogglesACell", () -> rightClickTogglesACell(context));
            run(context, failures, "resetNeedsTwoPresses", () -> resetNeedsTwoPresses(context));
            run(context, failures, "namesAndGlowStayOnTheClient", () -> namesAndGlowStayOnTheClient(context, world));
            run(context, failures, "aScoopedFishCounts", () -> aScoopedFishCounts(context, world));
            run(context, failures, "fishTabOpens", () -> fishTabOpens(context));
            if (FabricLoader.getInstance().isModLoaded("fancytoasts")) {
                run(context, failures, "fancyToastsShowsRarityAndFanfare",
                        () -> fancyToastsShowsRarityAndFanfare(context));
            }
            if (!failures.isEmpty()) {
                throw new AssertionError(failures.size() + " failed: " + String.join("; ", failures));
            }
        }
    }

    /** Runs every check even when an earlier one fails, so one run shows each failure. */
    private static void run(ClientGameTestContext context, List<String> failures, String name, Runnable test) {
        try {
            test.run();
            System.out.println("[rff-test] PASS " + name);
        } catch (RuntimeException | AssertionError e) {
            System.out.println("[rff-test] FAIL " + name + ": " + e);
            failures.add(name);
            context.runOnClient(client -> client.setScreenAndShow(null));
            context.waitTicks(5);
        }
    }

    private static int rarePacked() {
        // Kob, white body, orange pattern is not one of the 22 named commons.
        int packed = new TropicalFish.Variant(TropicalFish.Pattern.KOB, DyeColor.WHITE, DyeColor.ORANGE)
                .getPackedId();
        for (TropicalFish.Variant common : TropicalFish.COMMON_VARIANTS) {
            check(common.getPackedId() != packed, "the chosen rare variant is a common");
        }
        return packed;
    }

    private static void rareFirstCatchPlaysFanfare() {
        int common = TropicalFish.COMMON_VARIANTS.get(0).getPackedId();
        check(new NewCatchToast(rarePacked(), true).getSoundEvent() == SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                "a first rare catch must play the challenge fanfare");
        check(new NewCatchToast(common, false).getSoundEvent() == null,
                "a first common catch must stay quiet");
    }

    private static void openCollection(ClientGameTestContext context) {
        context.runOnClient(client -> client.setScreenAndShow(new CollectionScreen()));
        context.waitForScreen(CollectionScreen.class);
        context.waitTicks(2);
    }

    /** Moves the cursor to a grid cell of the first pattern page (layout of CollectionScreen.init). */
    private static void pointAtCell(ClientGameTestContext context, int row, int col) {
        double[] pos = context.computeOnClient(client -> {
            var window = client.getWindow();
            int panelWidth = 10 + 12 * COLORS.length + 10 + 130 + 10;
            int panelHeight = 10 + 24 + 12 * COLORS.length + 10;
            int gridX = (window.getGuiScaledWidth() - panelWidth) / 2 + 10;
            int gridY = (window.getGuiScaledHeight() - panelHeight) / 2 + 10 + 24;
            double scale = window.getScreenWidth() / (double) window.getGuiScaledWidth();
            return new double[] {(gridX + col * 12 + 6) * scale, (gridY + row * 12 + 6) * scale};
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTicks(1);
    }

    private static void rightClickTogglesACell(ClientGameTestContext context) {
        int row = 1;
        int col = 2;
        int packed = new TropicalFish.Variant(PATTERNS[0], COLORS[row], COLORS[col]).getPackedId();
        openCollection(context);
        check(!context.computeOnClient(client -> FishCollection.isCollected(packed)), "cell starts uncollected");
        pointAtCell(context, row, col);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(2);
        check(context.computeOnClient(client -> FishCollection.isCollected(packed)),
                "right-click must mark the fish collected");
        context.takeScreenshot("rff-collection-marked");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(2);
        check(!context.computeOnClient(client -> FishCollection.isCollected(packed)),
                "a second right-click must unmark it");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
    }

    private static void resetNeedsTwoPresses(ClientGameTestContext context) {
        context.runOnClient(client -> {
            FishCollection.markCollected(new TropicalFish.Variant(PATTERNS[0], COLORS[0], COLORS[0]).getPackedId());
            FishCollection.markCollected(new TropicalFish.Variant(PATTERNS[1], COLORS[3], COLORS[4]).getPackedId());
            FishCollection.markCollected(new TropicalFish.Variant(PATTERNS[2], COLORS[5], COLORS[6]).getPackedId());
            FishCollection.addCatch(new TropicalFish.Variant(PATTERNS[2], COLORS[5], COLORS[6]).getPackedId());
        });
        check(context.computeOnClient(client -> FishCollection.collectedTotal()) == 3, "three fish set up");
        openCollection(context);
        context.clickScreenButton("Reset");
        context.waitTicks(2);
        check(context.computeOnClient(client -> FishCollection.collectedTotal()) == 3,
                "one Reset press must not wipe the collection");
        context.takeScreenshot("rff-collection-reset-armed");
        context.clickScreenButton("Sure?");
        context.waitTicks(2);
        check(context.computeOnClient(client -> FishCollection.collectedTotal()) == 0,
                "the confirming press must empty the collection");
        check(context.computeOnClient(client -> FishCollection.totalCatches()) == 0,
                "reset must clear the catch counts too");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
    }

    private static void summon(TestSingleplayerContext world, String at, String extra) {
        world.getServer().runCommand("summon tropical_fish " + at + " {NoAI:1b,NoGravity:1b,Invulnerable:1b,Variant:"
                + rarePacked() + extra + "}");
    }

    private static TropicalFish clientFish(net.minecraft.client.Minecraft client) {
        for (var entity : client.level.entitiesForRendering()) {
            if (entity instanceof TropicalFish fish) {
                return fish;
            }
        }
        return null;
    }

    private static List<TropicalFish> serverFish(net.minecraft.server.MinecraftServer server) {
        List<TropicalFish> found = new ArrayList<>();
        server.overworld().getAllEntities().forEach(entity -> {
            if (entity instanceof TropicalFish fish) {
                found.add(fish);
            }
        });
        return found;
    }

    private static void namesAndGlowStayOnTheClient(ClientGameTestContext context, TestSingleplayerContext world) {
        context.runOnClient(client -> {
            TropicalFishConfig.get().namesEnabled = true;
            TropicalFishConfig.get().glowOnlyUncollected = false;
            TropicalFishConfig.get().glowMode = TropicalFishConfig.GlowMode.RARE;
        });
        world.getServer().runCommand("kill @e[type=tropical_fish]");
        world.getServer().runCommand("tp @p 0.5 -60 0.5 0 0");
        summon(world, "0.5 -58.6 3.5", "");
        context.waitFor(client -> clientFish(client) != null);
        context.waitTicks(20);
        context.takeScreenshot("rff-fish-label");
        check(context.computeOnClient(client -> clientFish(client).hasCustomName()), "a rare fish has its label");
        check(context.computeOnClient(client -> clientFish(client).isCurrentlyGlowing()), "a rare fish glows");
        world.getServer().runOnServer(server -> {
            check(serverFish(server).size() == 1, "one fish in the world");
            check(!serverFish(server).getFirst().hasCustomName(), "the label is not saved with the fish");
            check(!serverFish(server).getFirst().isCurrentlyGlowing(), "the world's own fish does not glow");
        });
        context.runOnClient(client -> TropicalFishConfig.get().glowMode = TropicalFishConfig.GlowMode.OFF);
        context.waitTicks(5);
        check(!context.computeOnClient(client -> clientFish(client).isCurrentlyGlowing()), "off means off");

        world.getServer().runCommand("kill @e[type=tropical_fish]");
        context.waitTicks(30);
        summon(world, "0.5 -58.6 3.5", ",CustomName:\"Bob\"");
        context.waitFor(client -> clientFish(client) != null);
        context.runOnClient(client -> TropicalFishConfig.get().namesEnabled = false);
        context.waitTicks(20);
        world.getServer().runOnServer(server -> check(serverFish(server).getFirst().hasCustomName(),
                "a name the player gave stays when labels are off"));
        world.getServer().runCommand("kill @e[type=tropical_fish]");
        context.waitTicks(30);
    }

    private static void aScoopedFishCounts(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode survival @p");
        world.getServer().runCommand("item replace entity @p weapon.mainhand with water_bucket");
        world.getServer().runCommand("tp @p 0.5 -60 0.5 0 0");
        summon(world, "0.5 -58.6 2.5", "");
        context.waitFor(client -> clientFish(client) != null);
        context.waitTicks(10);
        int before = context.computeOnClient(client -> FishCollection.catches(rarePacked()));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(context.computeOnClient(client -> FishCollection.catches(rarePacked())) == before,
                "a catch waits for the server's answer");
        context.waitTicks(40);
        check(context.computeOnClient(client -> FishCollection.catches(rarePacked())) == before + 1,
                "the scooped fish counts once");
    }

    private static void fishTabOpens(ClientGameTestContext context) {
        context.runOnClient(client -> {
            for (int i = 0; i < PATTERNS.length; i++) {
                FishCollection.markCollected(new TropicalFish.Variant(PATTERNS[i], COLORS[i], COLORS[15 - i]).getPackedId());
            }
            client.setScreenAndShow(new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(
                    client.player.connection.getAdvancements()));
        });
        context.waitTicks(5);
        // The scooped fish has earned Husbandry, so ours is the second tab.
        clickInAdvancements(context, 32 + 14, -12);
        context.takeScreenshot("rff-fish-tab");
        // The page is up when a click on its first pattern opens the collection.
        clickInAdvancements(context, 9 + 66 + 13, 18 + 4 + 13);
        context.waitForScreen(CollectionScreen.class);
        context.runOnClient(client -> client.setScreenAndShow(null));
        context.waitTicks(5);
    }

    /** Left-clicks a point counted from the advancement window's corner. */
    private static void clickInAdvancements(ClientGameTestContext context, int x, int y) {
        double[] pos = context.computeOnClient(client -> {
            var window = client.getWindow();
            double scale = window.getScreenWidth() / (double) window.getGuiScaledWidth();
            return new double[] {((window.getGuiScaledWidth() - 252) / 2 + x) * scale,
                    ((window.getGuiScaledHeight() - 140) / 2 + y) * scale};
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }

    /** The toast the mod shows for a first catch (its private milestoneToast). */
    private static Toast catchToast(int packed, boolean rare) {
        try {
            Method method = RareFishFinderClient.class.getDeclaredMethod("milestoneToast", int.class, boolean.class);
            method.setAccessible(true);
            return (Toast) method.invoke(null, packed, rare);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("milestoneToast not reachable", e);
        }
    }

    private static void fancyToastsShowsRarityAndFanfare(ClientGameTestContext context) {
        FancyToastsProbe.BANNERS.clear();
        FancyToastsProbe.SOUNDS.clear();
        context.runOnClient(client -> Toasts.show(catchToast(rarePacked(), true)));
        context.waitFor(client -> !FancyToastsProbe.BANNERS.isEmpty() && !FancyToastsProbe.SOUNDS.isEmpty(), 400);
        context.waitTicks(50);
        context.takeScreenshot("rff-fancy-rare-catch");
        String banner = FancyToastsProbe.BANNERS.get(0);
        String sound = FancyToastsProbe.SOUNDS.get(0);
        System.out.println("[rff-test] fancy rare banner='" + banner + "' sound=" + sound);
        check(banner.equals("Rare fish collected!"), "Fancy Toasts banner must name the rarity, was '" + banner + "'");
        check(sound.endsWith("ui.toast.challenge_complete"), "a rare catch must play the challenge fanfare, was " + sound);

        int common = TropicalFish.COMMON_VARIANTS.get(0).getPackedId();
        context.runOnClient(client -> Toasts.show(catchToast(common, false)));
        context.waitFor(client -> FancyToastsProbe.BANNERS.size() >= 2, 1200);
        String commonBanner = FancyToastsProbe.BANNERS.get(1);
        System.out.println("[rff-test] fancy common banner='" + commonBanner + "' sound=" + FancyToastsProbe.SOUNDS.get(1));
        check(commonBanner.equals("New fish collected!"),
                "Fancy Toasts banner for a common must say so, was '" + commonBanner + "'");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
