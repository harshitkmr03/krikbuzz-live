package com.krikbuzz.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

public class AiDtos {

    public record AskRequest(
            @NotBlank(message = "Question cannot be empty")
            @Size(max = 300, message = "Question must be 300 characters or fewer")
            String question
    ) {}

    public record AskResponse(
            String answer,
            boolean grounded,
            boolean refused,
            String source,
            int numbersVerified,
            List<String> citations
    ) {}

    public record InningsSummaryDto(
            int innings,
            String battingTeam,
            int runs,
            int wickets,
            String overs,
            double runRate,
            String summary,
            List<String> highlights,
            String source,
            Instant createdAt
    ) {
        public static InningsSummaryDto from(InningsSummary s) {
            List<String> list = s.getHighlightsJoined().isBlank()
                    ? List.of()
                    : Arrays.stream(s.getHighlightsJoined().split("\\|\\|")).toList();
            return new InningsSummaryDto(
                    s.getInnings(), s.getBattingTeam(), s.getRuns(), s.getWickets(),
                    s.getOversText(), s.getRunRate(), s.getSummary(), list,
                    s.getSource(), s.getCreatedAt()
            );
        }
    }

    public record SummariesResponse(String matchId, List<InningsSummaryDto> summaries) {}
}
