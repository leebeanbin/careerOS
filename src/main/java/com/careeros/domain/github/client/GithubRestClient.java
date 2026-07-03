package com.careeros.domain.github.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Base64;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class GithubRestClient implements GithubClient {

    private static final int MAX_REPOS = 100;
    /** Public: AiGithubEvidenceExtractor derives its config-file set from this to avoid list drift. */
    public static final List<String> TARGET_FILES = List.of(
            "build.gradle", "pom.xml", "package.json", "requirements.txt",
            "Dockerfile", "docker-compose.yml", "README.md",
            ".github/workflows/ci.yml", ".github/workflows/ci.yaml",
            ".github/workflows/build.yml", ".github/workflows/build.yaml",
            ".github/workflows/main.yml"
    );

    private final RestClient apiClient;
    private final RestClient oauthClient;
    private final ObjectMapper objectMapper;
    private final String clientId;
    private final String clientSecret;

    public GithubRestClient(
            @Value("${app.github.api-base-url:https://api.github.com}") String apiBaseUrl,
            @Value("${app.github.oauth-base-url:https://github.com}") String oauthBaseUrl,
            @Value("${app.github.oauth.client-id:}") String clientId,
            @Value("${app.github.oauth.client-secret:}") String clientSecret,
            ObjectMapper objectMapper) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.objectMapper = objectMapper;
        this.apiClient = RestClient.builder()
                .baseUrl(apiBaseUrl)
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
        this.oauthClient = RestClient.builder()
                .baseUrl(oauthBaseUrl)
                .defaultHeader("Accept", "application/json")
                .build();
    }

    @Override
    public String exchangeCodeForToken(String code) {
        try {
            String responseBody = oauthClient.post()
                    .uri("/login/oauth/access_token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("client_id", clientId, "client_secret", clientSecret, "code", code))
                    .retrieve()
                    .body(String.class);

            Map<String, Object> response = objectMapper.readValue(responseBody, new TypeReference<>() {});
            String token = (String) response.get("access_token");
            if (token == null || token.isBlank()) {
                throw new DomainException(ErrorCode.EXTERNAL_API_FAILED, "GitHub OAuth 토큰 교환 실패: " + response.get("error"));
            }
            return token;
        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            throw new DomainException(ErrorCode.EXTERNAL_API_FAILED, "GitHub OAuth 토큰 교환 중 오류: " + e.getMessage());
        }
    }

    @Override
    public GithubUserProfile fetchUserProfile(String token) {
        try {
            String body = apiClient.get()
                    .uri("/user")
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(String.class);
            GithubUserJson user = objectMapper.readValue(body, GithubUserJson.class);
            return new GithubUserProfile(String.valueOf(user.id()), user.login(), user.name());
        } catch (HttpClientErrorException e) {
            throw new DomainException(ErrorCode.EXTERNAL_API_FAILED, "GitHub 사용자 프로필 조회 실패: " + e.getStatusCode());
        } catch (Exception e) {
            throw new DomainException(ErrorCode.EXTERNAL_API_FAILED, "GitHub 사용자 프로필 조회 중 오류: " + e.getMessage());
        }
    }

    @Override
    public List<RepositorySnapshot> fetchRepositories(String username, String token) {
        try {
            String uri = token != null
                    ? "/user/repos?per_page=" + MAX_REPOS + "&sort=pushed&type=owner"
                    : "/users/" + username + "/repos?per_page=" + MAX_REPOS + "&sort=pushed&type=owner";

            RestClient.RequestHeadersSpec<?> request = apiClient.get().uri(uri);
            if (token != null) request = request.header("Authorization", "Bearer " + token);

            String body = request.retrieve().body(String.class);
            List<GithubRepoJson> repos = objectMapper.readValue(body, new TypeReference<>() {});

            return repos.stream()
                    .map(r -> new RepositorySnapshot(
                            String.valueOf(r.id()), r.name(), r.fullName(), r.owner().login(),
                            r.defaultBranch(), r.language(), r.fork(), r.size(), List.of()))
                    .toList();
        } catch (Exception e) {
            log.error("GitHub 레포지토리 목록 조회 실패: username={}", username, e);
            throw new DomainException(ErrorCode.EXTERNAL_API_FAILED, "GitHub 레포지토리 목록 조회 실패: " + e.getMessage());
        }
    }

    @Override
    public List<GithubRepositoryFile> fetchRepositoryFiles(String token, String owner, String repo) {
        return fetchRepositoryFiles(token, owner, repo, TARGET_FILES);
    }

    @Override
    public List<GithubRepositoryFile> fetchRepositoryFiles(String token, String owner, String repo, List<String> paths) {
        return paths.stream()
                .map(path -> fetchFile(token, owner, repo, path))
                .filter(f -> f != null)
                .toList();
    }

    @Override
    public List<String> fetchRepositoryTree(String token, String owner, String repo, String branch) {
        try {
            String ref = branch != null && !branch.isBlank() ? branch : "HEAD";
            RestClient.RequestHeadersSpec<?> request = apiClient.get()
                    .uri("/repos/{owner}/{repo}/git/trees/{ref}?recursive=1", owner, repo, ref);
            if (token != null) request = request.header("Authorization", "Bearer " + token);

            String body = request.retrieve().body(String.class);
            GithubTreeJson tree = objectMapper.readValue(body, GithubTreeJson.class);
            if (tree.tree() == null) return List.of();
            return tree.tree().stream()
                    .filter(e -> "blob".equals(e.type()))
                    .map(GithubTreeEntryJson::path)
                    .toList();
        } catch (Exception e) {
            log.debug("GitHub 트리 조회 실패: {}/{} - {}", owner, repo, e.getMessage());
            return List.of();
        }
    }

    private GithubRepositoryFile fetchFile(String token, String owner, String repo, String path) {
        try {
            RestClient.RequestHeadersSpec<?> request = apiClient.get()
                    .uri("/repos/{owner}/{repo}/contents/{path}", owner, repo, path);
            if (token != null) request = request.header("Authorization", "Bearer " + token);

            String body = request.retrieve().body(String.class);
            GithubContentJson content = objectMapper.readValue(body, GithubContentJson.class);

            String decoded = "base64".equals(content.encoding())
                    ? new String(Base64.getDecoder().decode(content.content().replaceAll("\\s", "")))
                    : content.content();
            return new GithubRepositoryFile(path, decoded, content.sha());
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 404) return null;
            log.debug("GitHub 파일 조회 실패: {}/{}/{} - {}", owner, repo, path, e.getStatusCode());
            return null;
        } catch (Exception e) {
            log.debug("GitHub 파일 파싱 오류: {}/{}/{} - {}", owner, repo, path, e.getMessage());
            return null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GithubUserJson(long id, String login, String name) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GithubRepoJson(
            long id, String name, @JsonProperty("full_name") String fullName,
            GithubOwnerJson owner, @JsonProperty("default_branch") String defaultBranch,
            String language, boolean fork, int size
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GithubOwnerJson(String login) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GithubContentJson(String path, String content, String encoding, String sha) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GithubTreeJson(List<GithubTreeEntryJson> tree) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GithubTreeEntryJson(String path, String type) {}

    @Override
    public List<String> fetchPinnedRepositoryNames(String username, String token) {
        String query = """
                {"query": "{ user(login: \\"%s\\") { pinnedItems(first: 6, types: REPOSITORY) { nodes { ... on Repository { name } } } } }"}
                """.formatted(username);
        try {
            RestClient.RequestHeadersSpec<?> request = apiClient.post()
                    .uri("https://api.github.com/graphql")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(query);
            if (token != null) request = request.header("Authorization", "Bearer " + token);

            String body = request.retrieve().body(String.class);
            @SuppressWarnings("unchecked")
            Map<String, Object> root = objectMapper.readValue(body, Map.class);
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) root.get("data");
            if (data == null) return List.of();
            @SuppressWarnings("unchecked")
            Map<String, Object> user = (Map<String, Object>) data.get("user");
            if (user == null) return List.of();
            @SuppressWarnings("unchecked")
            Map<String, Object> pinnedItems = (Map<String, Object>) user.get("pinnedItems");
            if (pinnedItems == null) return List.of();
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> nodes = (List<Map<String, Object>>) pinnedItems.get("nodes");
            if (nodes == null) return List.of();
            return nodes.stream()
                    .map(n -> (String) n.get("name"))
                    .filter(name -> name != null)
                    .toList();
        } catch (Exception e) {
            log.warn("GitHub pinned repo fetch failed for {}: {}", username, e.getMessage());
            return List.of();
        }
    }
}
