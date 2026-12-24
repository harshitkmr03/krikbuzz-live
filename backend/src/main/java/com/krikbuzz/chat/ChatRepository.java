package com.krikbuzz.chat;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatRepository extends JpaRepository<ChatMessage, String> {
    List<ChatMessage> findTop60ByMatchIdOrderByCreatedAtDesc(String matchId);
    void deleteByMatchId(String matchId);
}
