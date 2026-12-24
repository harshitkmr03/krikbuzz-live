package com.krikbuzz.ai;

import com.krikbuzz.ai.AiDtos.AskRequest;
import com.krikbuzz.ai.AiDtos.AskResponse;
import com.krikbuzz.ai.AiDtos.SummariesResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}")
public class AiController {

    private final AskMatchService askMatchService;
    private final InningsSummaryService inningsSummaryService;

    public AiController(AskMatchService askMatchService,
                        InningsSummaryService inningsSummaryService) {
        this.askMatchService = askMatchService;
        this.inningsSummaryService = inningsSummaryService;
    }

    @PostMapping("/ask")
    public AskResponse askMatch(@PathVariable String id, @Valid @RequestBody AskRequest request) {
        return askMatchService.ask(id, request.question());
    }

    @GetMapping("/summary")
    public SummariesResponse getSummaries(@PathVariable String id) {
        return new SummariesResponse(id, inningsSummaryService.getSummaries(id));
    }
}
