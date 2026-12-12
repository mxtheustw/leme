package br.com.leme.chat;

import br.com.leme.web.CurrentUserId;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
class ChatController {

    private final ChatService chatService;

    ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    ChatResponse chat(@CurrentUserId Integer userId, @Valid @RequestBody ChatRequest request) {
        return chatService.chat(userId, request.messages());
    }
}
