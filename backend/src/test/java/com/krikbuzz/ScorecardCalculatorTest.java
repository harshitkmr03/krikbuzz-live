package com.krikbuzz;

import com.krikbuzz.ball.Ball;
import com.krikbuzz.match.ScorecardCalculator;
import com.krikbuzz.match.ScorecardCalculator.InningsCard;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScorecardCalculatorTest {

    @Test
    void formatsOversUsingLegalBallsOnly() {
        assertEquals("0.0", ScorecardCalculator.formatOvers(0));
        assertEquals("0.5", ScorecardCalculator.formatOvers(5));
        assertEquals("1.0", ScorecardCalculator.formatOvers(6));
        assertEquals("2.3", ScorecardCalculator.formatOvers(15));
    }

    @Test
    void excludesWidesAndNoBallsFromLegalBallsAndHandlesByes() {
        Ball b1 = makeBall(1, 1, 1, 4, 4, 0, null, true, false, "4", 4, 0, "0.1");
        Ball b2 = makeBall(2, 1, 1, 1, 0, 1, "wide", false, false, "WD", 5, 0, "0.1");
        Ball b3 = makeBall(3, 1, 1, 5, 4, 1, "noball", false, false, "4NB", 10, 0, "0.1");
        Ball b4 = makeBall(4, 1, 1, 2, 0, 2, "bye", true, false, "2B", 12, 0, "0.2");
        Ball b5 = makeBall(5, 1, 1, 0, 0, 0, null, true, true, "W", 12, 1, "0.3");

        InningsCard card = ScorecardCalculator.buildInningsCard(1, "India", "Australia", List.of(b1, b2, b3, b4, b5));

        assertEquals(12, card.runs());
        assertEquals(1, card.wickets());
        assertEquals(3, card.legalBalls());
        assertEquals("0.3", card.overs());
        assertEquals(24.0, card.runRate());
        assertEquals(4, card.extras());
        assertEquals(1, card.wides());
        assertEquals(1, card.noBalls());
        assertEquals(2, card.byes());

        // Bowler conceded 4 + 1(wd) + 5(nb) + 0(W) = 10; 2 byes NOT charged to bowler
        assertEquals(10, card.bowlers().get(0).runsConceded());
        assertEquals(1, card.bowlers().get(0).wickets());
        assertEquals("0.3", card.bowlers().get(0).overs());
    }

    private Ball makeBall(int seq, int innings, int over, int runs, int batRuns, int extraRuns,
                          String extraType, boolean legal, boolean wicket, String shortCode,
                          int teamScore, int teamWickets, String oversText) {
        Ball b = new Ball();
        b.setId("b-" + seq);
        b.setMatchId("demo");
        b.setSeq(seq);
        b.setInnings(innings);
        b.setOverNumber(over);
        b.setBallInOver(seq);
        b.setBattingTeam("India");
        b.setBowlingTeam("Australia");
        b.setBatter("Rohit Sharma");
        b.setNonStriker("Virat Kohli");
        b.setBowler("Mitchell Starc");
        b.setRuns(runs);
        b.setBatRuns(batRuns);
        b.setExtraRuns(extraRuns);
        b.setExtraType(extraType);
        b.setLegal(legal);
        b.setWicket(wicket);
        b.setWicketType(wicket ? "bowled" : null);
        b.setDismissedBatter(wicket ? "Rohit Sharma" : null);
        b.setTeamScore(teamScore);
        b.setTeamWickets(teamWickets);
        b.setOversText(oversText);
        b.setRunRate(ScorecardCalculator.computeRunRate(teamScore, 1));
        b.setShortCode(shortCode);
        b.setCreatedAt(Instant.now());
        return b;
    }
}
