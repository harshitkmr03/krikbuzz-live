package com.krikbuzz.ball;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, String> {

    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, int seq);

    List<Ball> findByMatchIdOrderBySeqAsc(String matchId);

    List<Ball> findByMatchIdAndInningsOrderBySeqAsc(String matchId, int innings);

    List<Ball> findByMatchIdAndInningsAndOverNumberOrderBySeqAsc(String matchId, int innings, int overNumber);

    Optional<Ball> findFirstByMatchIdOrderBySeqDesc(String matchId);

    @Query("SELECT COALESCE(MAX(b.seq), 0) FROM Ball b WHERE b.matchId = :matchId")
    int findMaxSeq(@Param("matchId") String matchId);

    @Modifying
    @Transactional
    @Query("UPDATE Ball b SET b.commentary = :commentary, b.commentarySource = :source WHERE b.matchId = :matchId AND b.seq = :seq")
    int updateCommentary(@Param("matchId") String matchId,
                         @Param("seq") int seq,
                         @Param("commentary") String commentary,
                         @Param("source") String source);

    void deleteByMatchId(String matchId);
}
