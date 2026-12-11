package br.com.leme.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Cria ou atualiza um usuário pela linha de comando e encerra a aplicação:
 * ./mvnw spring-boot:run -Dspring-boot.run.arguments="create-user --name='Seu Nome' --email=voce@email.com --password=suaSenha"
 */
@Component
class CreateUserCommand implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CreateUserCommand.class);

    private final UserService userService;
    private final ApplicationContext context;

    CreateUserCommand(UserService userService, ApplicationContext context) {
        this.userService = userService;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!args.getNonOptionArgs().contains("create-user")) {
            return;
        }
        int exitCode = 0;
        try {
            MeResponse user = userService.createOrUpdate(single(args, "name"), single(args, "email"), single(args, "password"));
            log.info("Usuário pronto: #{} {} <{}>", user.id(), user.name(), user.email());
        } catch (IllegalArgumentException e) {
            log.error("Não foi possível criar o usuário: {}", e.getMessage());
            exitCode = 1;
        }
        int code = exitCode;
        System.exit(SpringApplication.exit(context, () -> code));
    }

    private static String single(ApplicationArguments args, String name) {
        List<String> values = args.getOptionValues(name);
        return values == null || values.isEmpty() ? null : values.getFirst();
    }
}
