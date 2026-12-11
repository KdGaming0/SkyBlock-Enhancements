package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissingEnchantResolverTest {

    private static final String CATALOG_JSON = """
            {
              "enchants": {
                "SWORD": ["sharpness", "smite", "giant_killer", "knockback", "PROSECUTE", "ultimate_swarm", "ultimate_soul_eater"],
                "FARMING TOOL": ["turbo_wheat", "pristine"]
              },
              "enchant_pools": [
                ["sharpness", "smite"]
              ],
              "enchants_xp_cost": {
                "sharpness": [1, 2, 3, 4, 5, 6, 7],
                "smite": [1, 2, 3, 4, 5],
                "giant_killer": [1, 2, 3, 4, 5],
                "knockback": [1, 2],
                "PROSECUTE": [1, 2, 3, 4, 5, 6],
                "ultimate_swarm": [1, 2, 3, 4, 5],
                "turbo_wheat": [1, 2, 3, 4, 5],
                "pristine": [1, 2, 3, 4, 5]
              },
              "max_xp_table_levels": {
                "sharpness": 5,
                "PROSECUTE": 5
              }
            }
            """;

    @Test
    void respectsConflictPoolsAndCollapsesUltimates() {
        MissingEnchantResolver resolver = new MissingEnchantResolver(EnchantCatalog.parse(CATALOG_JSON));

        // Sharpness satisfies [sharpness, smite]; no ultimate -> single placeholder.
        assertEquals(
                List.of("Giant Killer", "Knockback", "Prosecute", "Ultimate enchant"),
                resolver.findMissingEnchantNames("SWORD", Set.of("sharpness")));

        // Having any ultimate removes the generic Ultimate enchant prompt.
        assertEquals(
                List.of("Giant Killer", "Knockback", "Prosecute"),
                resolver.findMissingEnchantNames("SWORD", Set.of("smite", "ultimate_swarm")));
    }

    @Test
    void skipsAllMissingEnchantsWhenOneForAllIsPresent() {
        MissingEnchantResolver resolver = new MissingEnchantResolver(EnchantCatalog.parse(CATALOG_JSON));
        assertTrue(resolver.findMissingEnchantNames("SWORD", Set.of("ultimate_one_for_all")).isEmpty());
    }

    @Test
    void formatsTurboAndPrismaticPrettyNamesAndNotMaxedArrows() {
        MissingEnchantResolver resolver = new MissingEnchantResolver(EnchantCatalog.parse(CATALOG_JSON));

        assertEquals(
                List.of("Prismatic", "Turbo-Wheat"),
                resolver.findMissingEnchantNames("FARMING TOOL", Set.of()));

        assertEquals(
                List.of("Prismatic II→V", "Prosecute V→VI", "Sharpness V→VII", "Swarm III→V"),
                resolver.findNotMaxedEnchantNames(Map.of(
                        "sharpness", 5,
                        "prosecute", 5,
                        "giant_killer", 5,
                        "ultimate_swarm", 3,
                        "pristine", 2)));
    }

    @Test
    void tableMaxTargetIgnoresTier6And7UpgradesWhileKeepingNonTableMax() {
        MissingEnchantResolver resolver = new MissingEnchantResolver(EnchantCatalog.parse(CATALOG_JSON));

        // Sharpness V and Prosecute V are at table max (5), so only Sharpness IV? No, here Swarm III→V
        // (no table max entry, falls back to absolute max 5) and Sharpness below 5 are flagged.
        assertEquals(
                List.of("Sharpness IV→V", "Swarm III→V"),
                resolver.findNotMaxedEnchantNames(
                        Map.of("sharpness", 4, "prosecute", 5, "ultimate_swarm", 3),
                        NotMaxedLevelTarget.TABLE_MAX,
                        Set.of()));

        assertTrue(resolver.findNotMaxedEnchantNames(
                Map.of("sharpness", 5, "prosecute", 5),
                NotMaxedLevelTarget.TABLE_MAX,
                Set.of()).isEmpty());
    }

    @Test
    void exclusionsMatchDisplayNamesRawIdsHyphensAndUltimatePlaceholder() {
        MissingEnchantResolver resolver = new MissingEnchantResolver(EnchantCatalog.parse(CATALOG_JSON));

        Set<String> swordExclusions = MissingEnchantResolver.normalizeExclusions(
                List.of("Knockback", "giant_killer", "Ultimate enchant"));
        assertEquals(
                List.of("Prosecute"),
                resolver.findMissingEnchantNames("SWORD", Set.of("sharpness"), swordExclusions));

        Set<String> farmingExclusions = MissingEnchantResolver.normalizeExclusions(
                List.of("turbo wheat", "Prismatic"));
        assertTrue(resolver.findMissingEnchantNames("FARMING TOOL", Set.of(), farmingExclusions).isEmpty());

        Set<String> notMaxedExclusions = MissingEnchantResolver.normalizeExclusions(
                List.of("Swarm", "pristine"));
        assertEquals(
                List.of("Sharpness V→VII"),
                resolver.findNotMaxedEnchantNames(
                        Map.of("sharpness", 5, "ultimate_swarm", 3, "pristine", 2),
                        NotMaxedLevelTarget.ABSOLUTE_MAX,
                        notMaxedExclusions));
    }
}
