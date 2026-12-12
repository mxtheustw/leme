package br.com.leme.user;

import br.com.leme.web.CurrentUserId;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
class MeController {

    private final UserService userService;

    MeController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    MeResponse me(@CurrentUserId Integer userId) {
        return userService.me(userId);
    }

    @PutMapping("/telegram")
    MeResponse changeTelegram(@CurrentUserId Integer userId, @Valid @RequestBody TelegramRequest request) {
        return userService.changeTelegram(userId, request);
    }
}
