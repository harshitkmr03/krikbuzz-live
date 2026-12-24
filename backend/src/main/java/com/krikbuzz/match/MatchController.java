package com.krikbuzz.match;

import com.krikbuzz.match.MatchStateDtos.MatchSummaryDto;
import com.krikbuzz.match.MatchStateDtos.MatchesResponse;
import com.krikbuzz.match.MatchStateDtos.ScorecardResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    @GetMapping
    public MatchesResponse listMatches() {
        return new MatchesResponse(matchService.listMatches());
    }

    @GetMapping("/{id}")
    public MatchSummaryDto getMatch(@PathVariable String id) {
        return matchService.getSummary(id);
    }

    @GetMapping("/{id}/scorecard")
    public ScorecardResponse getScorecard(@PathVariable String id) {
        return matchService.getScorecard(id);
    }
}
