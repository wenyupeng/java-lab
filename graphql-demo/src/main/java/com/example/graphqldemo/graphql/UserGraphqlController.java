package com.example.graphqldemo.graphql;

import com.example.graphqldemo.model.Post;
import com.example.graphqldemo.model.User;
import com.example.graphqldemo.repository.PostRepository;
import com.example.graphqldemo.repository.UserRepository;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

@Controller
public class UserGraphqlController {

    private final UserRepository userRepository;
    private final PostRepository postRepository;

    public UserGraphqlController(
            UserRepository userRepository,
            PostRepository postRepository
    ) {
        this.userRepository = userRepository;
        this.postRepository = postRepository;
    }

    @QueryMapping
    public List<User> users() {
        return userRepository.findAll();
    }

    @QueryMapping
    public User user(@Argument Long id) {
        return userRepository.findById(id).orElse(null);
    }

    @MutationMapping
    public User createUser(
            @Argument String name,
            @Argument String email
    ) {
        return userRepository.save(new User(name, email));
    }

    // Resolver for User.posts.
    // This method runs only when the client asks for the "posts" field.
    @SchemaMapping(typeName = "User", field = "posts")
    public List<Post> posts(User user) {
        return postRepository.findByAuthorId(user.getId());
    }
}
