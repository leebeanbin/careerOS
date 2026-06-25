package com.careeros.domain.candidate.event;

import com.careeros.domain.candidate.service.CandidateGraphBuilder;
import com.careeros.domain.github.event.GithubSyncedEvent;
import com.careeros.domain.resume.event.ResumeActivatedEvent;
import com.careeros.domain.resume.event.ResumeAnalyzedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CandidateEventListenerTest {

    @Mock CandidateGraphBuilder candidateGraphBuilder;
    @InjectMocks CandidateEventListener listener;

    @Test
    void onResumeAnalyzed_triggersRebuild() {
        listener.onResumeAnalyzed(new ResumeAnalyzedEvent(1L, "resume-1"));

        verify(candidateGraphBuilder).rebuild(1L, "resume-1");
    }

    @Test
    void onResumeActivated_triggersRebuild() {
        listener.onResumeActivated(new ResumeActivatedEvent(1L, "resume-2"));

        verify(candidateGraphBuilder).rebuild(1L, "resume-2");
    }

    @Test
    void onGithubSynced_triggersRebuildWithNullResumeId() {
        listener.onGithubSynced(new GithubSyncedEvent("sync-1", 1L, 5));

        verify(candidateGraphBuilder).rebuild(1L, null);
    }
}
