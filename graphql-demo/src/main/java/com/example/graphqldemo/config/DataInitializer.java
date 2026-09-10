package com.example.graphqldemo.config;

import com.example.graphqldemo.model.Post;
import com.example.graphqldemo.model.User;
import com.example.graphqldemo.repository.PostRepository;
import com.example.graphqldemo.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seedData(
            UserRepository userRepository,
            PostRepository postRepository
    ) {
        return args -> {
            if (userRepository.count() > 0) {
                return;
            }

            User alice = userRepository.save(
                    new User("Alice", "alice@example.com")
            );

            User bob = userRepository.save(
                    new User("Bob", "bob@example.com")
            );

            postRepository.save(
                    new Post(
                            "Learning GraphQL",
                            "My first GraphQL post.",
                            alice.getId()
                    )
            );

            postRepository.save(
                    new Post(
                            "GraphQL vs REST",
                            "GraphQL lets the client select fields.",
                            alice.getId()
                    )
            );

            postRepository.save(
                    new Post(
                            "PostgreSQL Basics",
                            "PostgreSQL stores the actual data.",
                            bob.getId()
                    )
            );
        };
    }
}
