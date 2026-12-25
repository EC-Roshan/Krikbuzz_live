package com.krikbuzz.live.ai;

import com.krikbuzz.live.ai.AiDtos.BallFacts;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class CommentaryValidator {

    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+\\b");
    private static final List<String> FORBIDDEN_TERMS = List.of(
            "mph", "km/h", "kph", "kmph", "stadium", "crowd", "weather", "record", "history"
    );

    public boolean isValid(String text, BallFacts facts, List<String> allSquadPlayerNames) {
        if (text == null || text.isBlank() || text.length() > 280) {
            return false;
        }
        if (text.contains("\n") || text.contains("\r")) {
            return false;
        }

        String lower = text.toLowerCase(Locale.ROOT);
        for (String forbidden : FORBIDDEN_TERMS) {
            if (lower.contains(forbidden)) {
                return false;
            }
        }

        Set<Integer> allowedNumbers = allowedNumbers(facts);
        Matcher matcher = NUMBER_PATTERN.matcher(text);
        while (matcher.find()) {
            int val;
            try {
                val = Integer.parseInt(matcher.group());
            } catch (NumberFormatException ex) {
                return false;
            }
            if (!allowedNumbers.contains(val)) {
                return false;
            }
        }

        if (allSquadPlayerNames != null) {
            for (String playerName : allSquadPlayerNames) {
                if (playerName.equalsIgnoreCase(facts.batterName()) || playerName.equalsIgnoreCase(facts.bowlerName())) {
                    continue;
                }
                if (lower.contains(playerName.toLowerCase(Locale.ROOT))) {
                    return false;
                }
            }
        }
        return true;
    }

    private Set<Integer> allowedNumbers(BallFacts facts) {
        Set<Integer> allowed = new HashSet<>();
        allowed.add((int) facts.ballSeq());
        allowed.add(facts.inningsNo());
        allowed.add(facts.overNumber());
        allowed.add(Math.max(0, facts.overNumber() - 1));
        allowed.add(facts.deliveryNo());
        allowed.add(facts.batRuns());
        allowed.add(facts.extras());
        allowed.add(facts.batRuns() + facts.extras());
        allowed.add(facts.totalRuns());
        allowed.add(facts.totalWickets());
        for (String part : facts.oversDisplay().split("\\.")) {
            try {
                allowed.add(Integer.parseInt(part));
            } catch (NumberFormatException ignored) {
            }
        }
        return allowed;
    }
}
