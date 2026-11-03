# GraphQL Full-Stack Demo

A small end-to-end GraphQL learning project:

```text
React UI
   |
   | Apollo Client
   | GraphQL Query / Mutation
   v
Spring Boot :8081/graphql
   |
   | QueryMapping / MutationMapping / SchemaMapping
   v
Spring Data JPA
   |
   | SQL
   v
PostgreSQL :5432
```

## What this demo teaches

- GraphQL schema definition
- Queries
- Mutations
- Variables
- Field resolvers / relationships
- React `useQuery`
- React `useMutation`
- Apollo Client caching
- PostgreSQL persistence

The application has two entities:

```text
User 1 -------- * Post
```

A `User` can have many `Post`s.

## Requirements

- Java 17+
- Maven 3.9+
- Node.js
- Docker

## 1. Start PostgreSQL

From the project root:

```bash
docker compose up -d
```

Database:

```text
host: localhost
port: 5432
database: graphql_demo
username: postgres
password: postgres
```

## 2. Start the Spring Boot backend

```bash
cd backend
mvn spring-boot:run
```

GraphQL API:

```text
http://localhost:8081/graphql
```

GraphiQL:

```text
http://localhost:8081/graphiql
```

## 3. Start the React frontend

Open another terminal:

```bash
cd frontend
npm install
npm run dev
```

Open:

```text
http://localhost:5173
```

## Try the API directly in GraphiQL

### Query users and nested posts

```graphql
query GetUsers {
  users {
    id
    name
    email
    posts {
      id
      title
      content
    }
  }
}
```

### Query posts and their authors

```graphql
query GetPosts {
  posts {
    id
    title
    author {
      id
      name
    }
  }
}
```

### Create a user

```graphql
mutation CreateUser($name: String!, $email: String!) {
  createUser(name: $name, email: $email) {
    id
    name
    email
  }
}
```

Variables:

```json
{
  "name": "Charlie",
  "email": "charlie@example.com"
}
```

### Create a post

```graphql
mutation CreatePost(
  $title: String!
  $content: String
  $authorId: ID!
) {
  createPost(
    title: $title
    content: $content
    authorId: $authorId
  ) {
    id
    title
    content
    author {
      id
      name
    }
  }
}
```

Variables:

```json
{
  "title": "My first GraphQL post",
  "content": "GraphQL is becoming clearer.",
  "authorId": "1"
}
```

## Trace one query through the entire application

The React component executes:

```graphql
query GetUsers {
  users {
    id
    name
    posts {
      id
      title
    }
  }
}
```

Flow:

```text
1. React App
      |
      | useQuery(GET_USERS)
      v
2. Apollo Client
      |
      | HTTP POST /graphql
      v
3. Spring GraphQL
      |
      | Query.users
      v
4. UserGraphqlController.users()
      |
      | userRepository.findAll()
      v
5. PostgreSQL
      |
      | SELECT ...
      v
6. User.posts field is requested
      |
      | @SchemaMapping
      v
7. UserGraphqlController.posts(user)
      |
      | postRepository.findByAuthorId(user.id)
      v
8. PostgreSQL
      |
      | SELECT ...
      v
9. GraphQL builds JSON response
      |
      v
10. Apollo Client cache
      |
      v
11. React renders the users and posts
```

This is the key GraphQL mental model:

```text
GraphQL schema
      |
      v
Resolver
      |
      v
Service / Repository
      |
      v
Database
```

GraphQL does not store data. PostgreSQL stores the data; GraphQL describes and resolves the API.
