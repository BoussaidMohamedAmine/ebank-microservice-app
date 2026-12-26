package ma.ebank.app.creditservice.events;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Crée les deux topics au démarrage s'ils n'existent pas (3 partitions, la référence sert de clé). */
@Configuration
@EnableScheduling
public class KafkaTopicsConfig {

    @Bean
    NewTopic creditRequestedTopic(@Value("${app.topics.requested}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic creditDecidedTopic(@Value("${app.topics.decided}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
