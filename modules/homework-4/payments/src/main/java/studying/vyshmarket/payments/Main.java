package studying.vyshmarket.payments;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import studying.vyshmarket.common.MessagingConfiguration;

@SpringBootApplication
@Import(MessagingConfiguration.class)
public class Main {
    public static void main(String[] args) {
        SpringApplication.run(Main.class, args);
    }
}
