package com.krikbuzz.ball;

import com.krikbuzz.ball.BallDtos.BallDto;
import com.krikbuzz.ball.BallDtos.BallsResponse;
import com.krikbuzz.match.MatchService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{id}/balls")
public class BallController {

    private final BallRepository ballRepository;
    private final MatchService matchService;

    public BallController(BallRepository ballRepository, MatchService matchService) {
        this.ballRepository = ballRepository;
        this.matchService = matchService;
    }

    @GetMapping
    public BallsResponse getBallsSince(
            @PathVariable String id,
            @RequestParam(name = "since", defaultValue = "0") int since
    ) {
        matchService.getMatchOrThrow(id);
        int safeSince = Math.max(0, since);
        List<BallDto> balls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(id, safeSince)
                .stream()
                .map(BallDto::from)
                .toList();
        int latestSeq = ballRepository.findMaxSeq(id);
        return new BallsResponse(id, safeSince, latestSeq, balls);
    }
}
