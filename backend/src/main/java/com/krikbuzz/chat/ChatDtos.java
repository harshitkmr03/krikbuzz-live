package com.krikbuzz.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public class ChatDtos {

    public record SendChatRequest(
            @NotBlank(message = "Message text cannot be empty")
            @Size(max = 350, message = "Message must be 350 characters or fewer")
            String text
    ) {}

    public record ChatMessageDto(
            String id,
            String matchId,
            String userId,
            String userName,
            String userRole,
            String text,
            Instant timestamp
    ) {
        public static ChatMessageDto from(ChatMessage m) {
            return new ChatMessageDto(m.getId(), m.getMatchId(), m.getUserId(), m.getUserName(),
                    m.getUserRole(), m.getText(), m.getCreatedAt());
        }
    }

    public record ChatHistoryResponse(String matchId, List<ChatMessageDto> messages) {}
}
