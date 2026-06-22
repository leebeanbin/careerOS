package com.careeros.domain.github.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

class GithubRestClientTest {

    WireMockServer wireMock;
    GithubRestClient client;

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        String base = "http://localhost:" + wireMock.port();
        client = new GithubRestClient(base, base, "client-id", "client-secret", new ObjectMapper());
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void fetchUserProfile_returnsLoginAndName() {
        wireMock.stubFor(get(urlEqualTo("/user"))
                .withHeader("Authorization", equalTo("Bearer my-token"))
                .willReturn(okJson("""
                        {"id": 12345, "login": "octocat", "name": "The Octocat"}
                        """)));

        GithubClient.GithubUserProfile profile = client.fetchUserProfile("my-token");

        assertThat(profile.login()).isEqualTo("octocat");
        assertThat(profile.name()).isEqualTo("The Octocat");
        assertThat(profile.id()).isEqualTo("12345");
    }

    @Test
    void fetchRepositories_withToken_callsUserRepos() {
        String reposJson = """
                [
                  {"id": 1, "name": "my-repo", "full_name": "octocat/my-repo",
                   "owner": {"login": "octocat"}, "default_branch": "main",
                   "language": "Java", "fork": false, "size": 200}
                ]
                """;
        wireMock.stubFor(get(urlPathEqualTo("/user/repos"))
                .withHeader("Authorization", equalTo("Bearer my-token"))
                .willReturn(okJson(reposJson)));

        List<RepositorySnapshot> repos = client.fetchRepositories("octocat", "my-token");

        assertThat(repos).hasSize(1);
        assertThat(repos.get(0).name()).isEqualTo("my-repo");
        assertThat(repos.get(0).language()).isEqualTo("Java");
        assertThat(repos.get(0).fork()).isFalse();
    }

    @Test
    void fetchRepositories_withoutToken_callsPublicRepos() {
        String reposJson = """
                [
                  {"id": 2, "name": "public-repo", "full_name": "octocat/public-repo",
                   "owner": {"login": "octocat"}, "default_branch": "main",
                   "language": "Python", "fork": false, "size": 50}
                ]
                """;
        wireMock.stubFor(get(urlPathEqualTo("/users/octocat/repos"))
                .willReturn(okJson(reposJson)));

        List<RepositorySnapshot> repos = client.fetchRepositories("octocat", null);

        assertThat(repos).hasSize(1);
        assertThat(repos.get(0).name()).isEqualTo("public-repo");
        assertThat(repos.get(0).language()).isEqualTo("Python");
    }

    @Test
    void fetchRepositoryFiles_returnsDecodedContent() {
        String encodedContent = Base64.getEncoder().encodeToString("dependencies {}".getBytes());
        wireMock.stubFor(get(urlPathEqualTo("/repos/octocat/my-repo/contents/build.gradle"))
                .willReturn(okJson("""
                        {"path": "build.gradle", "content": "%s\\n", "encoding": "base64", "sha": "abc123"}
                        """.formatted(encodedContent))));

        // Other files return 404
        wireMock.stubFor(get(urlMatching("/repos/octocat/my-repo/contents/.*"))
                .atPriority(10)
                .willReturn(notFound()));

        List<GithubRepositoryFile> files = client.fetchRepositoryFiles("my-token", "octocat", "my-repo");

        assertThat(files).hasSize(1);
        assertThat(files.get(0).path()).isEqualTo("build.gradle");
        assertThat(files.get(0).content()).isEqualTo("dependencies {}");
        assertThat(files.get(0).sha()).isEqualTo("abc123");
    }

    @Test
    void fetchRepositoryFiles_allMissing_returnsEmpty() {
        wireMock.stubFor(get(urlMatching("/repos/octocat/empty/contents/.*"))
                .willReturn(notFound()));

        List<GithubRepositoryFile> files = client.fetchRepositoryFiles(null, "octocat", "empty");

        assertThat(files).isEmpty();
    }
}
