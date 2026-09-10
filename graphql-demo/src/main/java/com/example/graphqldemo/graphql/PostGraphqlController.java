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
public class PostGraphqlController {

    private final PostRepository postRepository;
    private final UserRepository userRepository;

    public PostGraphqlController(
            PostRepository postRepository,
            UserRepository userRepository
    ) {
        this.postRepository = postRepository;
        this.userRepository = userRepository;
    }

    @QueryMapping
    public List<Post> posts() {
        return postRepository.findAll();
    }

    @MutationMapping
    public Post createPost(
            @Argument String title,
            @Argument String content,
            @Argument Long authorId
    ) {
        if (!userRepository.existsById(authorId)) {
            throw new IllegalArgumentException("User " + authorId + " does not exist");
        }

        return postRepository.save(
                new Post(title, content, authorId)
        );
    }

    // Resolver for Post.author.
    @SchemaMapping(typeName = "Post", field = "author")
    public User author(Post post) {
        return userRepository.findById(post.getAuthorId())
                .orElseThrow(() ->
                        new IllegalStateException("Author not found")
                );
    }
}
