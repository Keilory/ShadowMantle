package com.keilory.shadowmantle.core.feature;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ThreeWeirdosSolverTest {
    @Test
    void solvesAllSixKnownDialogueSets() {
        assertEquals(Optional.of("Alpha"), ThreeWeirdosSolver.solve(lines(
                "The reward is not in my chest!",
                "One of us is telling the truth!",
                "They are both telling the truth. The reward isn't in Alpha's chest."
        )));

        assertEquals(Optional.of("Beta"), ThreeWeirdosSolver.solve(lines(
                "We are all telling the truth!",
                "At least one of them is lying, and the reward is not in Gamma's chest.",
                "Alpha is telling the truth and the reward is in his chest."
        )));

        assertEquals(Optional.of("Beta"), ThreeWeirdosSolver.solve(lines(
                "My chest doesn't have the reward. At least one of the others is telling the truth!",
                "My chest doesn't have the reward we are all telling the truth.",
                "One of the others is lying."
        )));

        assertEquals(Optional.of("Alpha"), ThreeWeirdosSolver.solve(lines(
                "My chest has the reward and I'm telling the truth!",
                "They are both telling the truth, the reward is in Gamma's chest.",
                "They are both lying, the reward is in my chest!"
        )));

        assertEquals(Optional.of("Alpha"), ThreeWeirdosSolver.solve(lines(
                "The reward isn't in any of our chests.",
                "The reward is in my chest.",
                "The reward is not in my chest. They are both lying."
        )));

        assertEquals(Optional.of("Gamma"), ThreeWeirdosSolver.solve(lines(
                "Beta is telling the truth.",
                "My chest has the reward.",
                "Both of them are telling the truth. Also, Alpha has the reward in their chest."
        )));
    }

    @Test
    void requiresExactlyThreeStatements() {
        Map<String, String> incomplete = new LinkedHashMap<>();
        incomplete.put("Alpha", "The reward is not in my chest!");
        incomplete.put("Beta", "One of us is telling the truth!");

        assertEquals(Optional.empty(), ThreeWeirdosSolver.solve(incomplete));
    }

    @Test
    void rejectsUnsupportedStatements() {
        assertEquals(Optional.empty(), ThreeWeirdosSolver.solve(lines(
                "I like this room.",
                "The reward is in my chest.",
                "The reward is not in my chest."
        )));
    }

    private static Map<String, String> lines(String alpha, String beta, String gamma) {
        Map<String, String> dialogue = new LinkedHashMap<>();
        dialogue.put("Alpha", alpha);
        dialogue.put("Beta", beta);
        dialogue.put("Gamma", gamma);
        return dialogue;
    }
}
