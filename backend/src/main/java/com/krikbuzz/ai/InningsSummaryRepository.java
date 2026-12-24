package com.krikbuzz.ai;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InningsSummaryRepository extends JpaRepository<InningsSummary, String> {
    List<InningsSummary> findByMatchIdOrderByInningsAsc(String matchId);
    Optional<InningsSummary> findByMatchIdAndInnings(String matchId, int innings);
    void deleteByMatchId(String matchId);
}
