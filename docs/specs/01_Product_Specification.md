# CareerOS Product Specification v1.0

## 1. Product Vision

CareerOS is an AI Career Advisor for developers.

The product should feel less like a job board and more like a dedicated career consultant that continuously understands the user, monitors the job market, and recommends realistic next actions.

## 2. Problem

Developers, especially students, interns, juniors, and career switchers, face several problems:

- They do not know which roles they can realistically apply for.
- They do not know how their resume and GitHub evidence compare to job requirements.
- They waste time searching many job boards manually.
- They receive job listings without clear reasoning.
- They do not know which missing skills would meaningfully improve their chances.

Existing products are mostly job-centric. CareerOS is candidate-centric.

## 3. Target Users

### Primary

- Junior developers
- Students seeking internships
- Bootcamp graduates
- Developers seeking domestic and overseas opportunities
- Developers who have GitHub projects but weak resume positioning

### Secondary

- Mid-level developers exploring remote or overseas roles
- Career changers entering software roles
- Mentors or career coaches managing several candidates

## 4. Core Value Proposition

```text
CareerOS understands me,
tracks the market for me,
explains where I fit,
and tells me what to do next.
```

## 5. Product Positioning

CareerOS is not only:

- Resume analyzer
- Job search engine
- Applicant tracking tool

CareerOS is:

- AI Career Advisor
- Developer career graph builder
- Job market monitor
- Evidence-based job recommender
- Skill gap analyst

## 6. Core User Flow

```text
Sign up
  -> Upload Resume PDF
  -> Connect GitHub
  -> Set Preferences
  -> Candidate Graph Generated
  -> Jobs Collected and Normalized
  -> Matches Calculated
  -> Advisor Dashboard Generated
  -> User Opens Recommended Job
  -> User Clicks Apply Link
```

## 7. Functional Requirements

### FR-001 Resume Upload

Users can upload one or more PDF resumes.

Rules:

- PDF only for MVP.
- Maximum size: 10MB.
- Each upload creates a version.
- Latest successful analysis becomes the active resume profile.
- Failed analysis must not overwrite the active profile.

Output:

```json
{
  "resumeId": "resume_123",
  "status": "UPLOADED"
}
```

### FR-002 Resume Analysis

The system extracts structured career information from PDF resume text.

Pipeline:

```text
PDF
  -> Text Extraction
  -> Resume Section Detection
  -> Skill Extraction
  -> Project Extraction
  -> Experience Extraction
  -> Candidate Graph Update
```

Extracted fields:

- Name
- Email
- Links
- Education
- Work experience
- Projects
- Skills
- Certifications
- Languages
- Achievements

### FR-003 GitHub Connection

Users can connect GitHub by OAuth or provide a public GitHub username.

MVP supports:

- Public repository analysis
- Repository metadata
- Languages
- README extraction
- Dependency file analysis
- Basic code structure signals

OAuth is recommended for:

- Higher API rate limit
- Private repository support in future phases
- Better user identity linking

### FR-004 Candidate Graph

The system combines resume and GitHub evidence into a unified candidate graph.

The graph must capture:

- Skills
- Projects
- Evidence
- Career level
- Role fit
- Preferences
- Strengths
- Weaknesses

### FR-005 Job Collection

The system periodically collects job postings from supported sources.

MVP sources:

- Saramin, if API access is available
- Greenhouse
- Lever
- Ashby

Deferred or policy-sensitive:

- LinkedIn
- Wanted
- JobKorea
- JobPlanet

### FR-006 Job Normalization

Raw job postings are converted into a common schema.

Normalization includes:

- Role category
- Employment type
- Country
- Remote type
- Required skills
- Preferred skills
- Experience level
- Apply URL
- Source metadata

### FR-007 Job Search

Users can freely search jobs.

Filters:

- Keyword
- Role category
- Country
- Domestic or overseas
- Employment type
- Internship or full-time
- Remote, hybrid, onsite
- Visa sponsorship
- Junior-friendly
- Required skill
- Company

Search should combine:

- MongoDB Atlas Search
- Vector Search
- Rule-based filters

### FR-008 Job Recommendation

The system recommends jobs based on the Candidate Graph.

Recommendation factors:

- Skill match
- Evidence match
- Role fit
- Career level fit
- Preference fit
- Missing skill penalty
- Location and employment constraints

### FR-009 Match Explanation

Every recommendation must explain why it was recommended.

Example:

```json
{
  "score": 87,
  "reason": "Your Spring Boot, Redis, and PostgreSQL project evidence matches the core backend requirements.",
  "matchedSkills": ["Spring Boot", "Redis", "PostgreSQL"],
  "missingSkills": ["Docker", "AWS"],
  "evidence": [
    {
      "source": "github",
      "repo": "travel-mate",
      "skill": "Redis"
    }
  ]
}
```

### FR-010 AI Advisor Dashboard

The dashboard presents the user as if a personal career advisor is reporting.

Sections:

- Today's summary
- New jobs found
- Strong matches
- Jobs worth applying to now
- Skill gaps
- Career role recommendations
- Market trend insights
- Suggested next actions

Example:

```text
Today, 42 new backend-related jobs were found.
7 are strong matches.
3 are worth applying to immediately.

Docker appears in 63% of recent backend postings,
but there is no strong Docker evidence in your current profile.
```

### FR-011 Apply Link

Every job detail page must provide a direct apply link when available.

Rules:

- Store original source URL.
- Store normalized apply URL.
- Track click event.
- Do not auto-apply in MVP.

### FR-012 Application Tracking

Deferred to Phase 2.

States:

- Saved
- Planned
- Applied
- Coding test
- Interview
- Offer
- Rejected
- Withdrawn

## 8. Non-Functional Requirements

### Performance

- Resume upload response: under 1 second after file persistence.
- Resume analysis completion: under 60 seconds for MVP.
- Job search: under 1 second for common filters.
- Dashboard: under 2 seconds using cached advisor summary.

### Reliability

- Failed external source collection must not stop other collectors.
- Failed AI analysis must be retryable.
- Raw job data must be preserved before normalization.

### Security

- JWT access token.
- Refresh token rotation.
- GitHub OAuth token encryption at rest.
- Resume files stored privately.
- PII separated from analytics logs.

### Compliance

- Respect source terms of service.
- Prefer official APIs.
- Use crawling only when legally and technically acceptable.
- Store source URL and collected timestamp for every job.

## 9. MVP Scope

### Included

- PDF resume upload
- Resume text extraction
- Candidate Graph v1
- GitHub public repository analysis
- Greenhouse and Lever collectors
- Saramin collector if API key is available
- Job normalization
- Skill-based matching
- Evidence-based match explanation
- Advisor dashboard summary
- Apply link

### Excluded

- Auto-apply
- Full ATS tracking
- LinkedIn crawling
- Payment
- Mobile app
- Multi-language resume rewriting

## 10. Roadmap

### Phase 1

Build the core loop.

### Phase 2

Add application tracking, better advisor reports, portfolio/blog inputs.

### Phase 3

Add resume tailoring, interview preparation, weekly career reports.

### Phase 4

Add agentic workflows such as "prepare these 3 applications this week."

## 11. Detailed User Stories

### Epic 1: Resume-Based Candidate Understanding

#### US-001 Upload Resume PDF

As a user, I want to upload my resume PDF so that CareerOS can understand my background.

Acceptance criteria:

- Given I am authenticated, when I upload a PDF under 10MB, then a Resume record is created with status `UPLOADED`.
- Given I upload a non-PDF file, then the API returns `INVALID_RESUME_FORMAT`.
- Given I upload a PDF over 10MB, then the API returns `RESUME_TOO_LARGE`.
- Given the upload succeeds, then resume analysis is queued asynchronously.
- Given analysis fails, then the previous active Candidate Graph remains unchanged.

#### US-002 View Resume Analysis Result

As a user, I want to see what CareerOS extracted from my resume so that I can verify the profile.

Acceptance criteria:

- The user can see extracted skills, projects, education, experience, links, and certifications.
- Every extracted skill has a confidence score.
- Every extracted skill should show at least one evidence text when available.
- Low-confidence results are marked as "needs review".

#### US-003 Resume Versioning

As a user, I want multiple resume versions so that I can compare or replace my profile over time.

Acceptance criteria:

- Each upload creates a new resume version.
- The latest successfully analyzed resume can become the active resume.
- The user can delete an old resume.
- Deleting an active resume requires another resume or Candidate Graph source to remain active, or the profile enters `INCOMPLETE` state.

### Epic 2: GitHub-Based Evidence

#### US-010 Connect GitHub

As a developer, I want to connect GitHub so that CareerOS can verify my project skills.

Acceptance criteria:

- The user can connect GitHub through OAuth.
- The user can alternatively provide a public GitHub username for public-only analysis.
- OAuth tokens are encrypted at rest.
- The user can disconnect GitHub.
- Disconnecting GitHub removes future sync access but does not immediately delete previously generated evidence unless the user requests deletion.

#### US-011 Sync GitHub Repositories

As a user, I want CareerOS to sync my GitHub repositories so that my project evidence stays up to date.

Acceptance criteria:

- The system collects repository metadata.
- Forked repositories are excluded by default.
- Repositories can be manually included or excluded.
- Analysis is skipped if the repository content hash has not changed.
- The sync result shows analyzed, skipped, failed, and excluded counts.

#### US-012 Analyze Repository Evidence

As a user, I want CareerOS to infer technologies from my repositories so that job recommendations are evidence-based.

Acceptance criteria:

- The system analyzes README, dependency files, Docker files, workflow files, and directory structure.
- The system generates evidence records tied to repository paths.
- The system does not claim a skill from GitHub unless evidence exists.
- The user can inspect which repository supports a skill.

### Epic 3: Job Market Collection

#### US-020 Collect Jobs

As the system, I want to collect jobs from supported sources so that users can discover relevant opportunities.

Acceptance criteria:

- Each source collector can run independently.
- Failed source collection does not stop other collectors.
- Raw payload is stored before normalization.
- Each raw job stores source, sourceJobId, sourceUrl, contentHash, and collectedAt.
- Duplicate source jobs are upserted, not duplicated.

#### US-021 Normalize Jobs

As the system, I want to normalize raw jobs into a common schema so that search and matching work consistently.

Acceptance criteria:

- The normalizer extracts title, company, location, role category, employment type, experience level, skills, and apply URL.
- If normalization confidence is low, the job is stored with `NEEDS_REVIEW`.
- Jobs without apply URLs remain searchable but do not show an apply CTA.
- Normalization is idempotent for unchanged raw job content.

### Epic 4: Search and Recommendation

#### US-030 Free Job Search

As a user, I want to freely search jobs by keyword and filters so that I can explore beyond automatic recommendations.

Acceptance criteria:

- Search supports keyword, country, role category, employment type, remote type, source, required skill, and career level filters.
- Results are cursor-paginated.
- Results show source, title, company, match score when available, and apply link availability.
- Search returns under 1 second for common queries on indexed fields.

#### US-031 Recommended Jobs

As a user, I want recommended jobs based on my profile so that I can prioritize applications.

Acceptance criteria:

- Recommendations use active Candidate Graph.
- Each recommendation has score, explanation, matched skills, missing skills, and evidence.
- Jobs below a configured threshold are not shown in the primary recommended list.
- The user can save, hide, or open a job.

#### US-032 Apply Link

As a user, I want direct apply links so that recommendations lead to actual action.

Acceptance criteria:

- Job detail shows `Apply` if applyUrl exists.
- Clicking apply records an apply click event.
- The system opens the external source URL.
- CareerOS does not submit applications automatically in MVP.

### Epic 5: AI Career Advisor

#### US-040 Advisor Dashboard

As a user, I want a dashboard that summarizes my career status so that I know what to do today.

Acceptance criteria:

- Dashboard shows new jobs found, strong matches, apply-now recommendations, skill gaps, and next actions.
- Dashboard is generated from stored data and cached.
- The advisor text must cite evidence and must not invent skills.
- If Candidate Graph is incomplete, dashboard explains the missing setup step.

#### US-041 Role Recommendation

As a user, I want CareerOS to recommend roles beyond my initial assumptions so that I can discover realistic career paths.

Acceptance criteria:

- The system recommends role categories with fit scores.
- Role recommendations explain supporting evidence.
- Role recommendations include skill gaps for each role.
- Backend-only assumptions are avoided unless supported by user evidence.

## 12. Product States

### Candidate Onboarding State

```text
EMPTY
  -> RESUME_UPLOADED
  -> RESUME_ANALYZED
  -> GITHUB_CONNECTED
  -> CANDIDATE_GRAPH_READY
  -> MATCH_READY
  -> ADVISOR_READY
```

### Resume State

```text
UPLOADED
  -> TEXT_EXTRACTING
  -> TEXT_EXTRACTED
  -> ANALYZING
  -> ANALYZED
  -> FAILED
```

### Job State

```text
RAW_COLLECTED
  -> NORMALIZING
  -> ACTIVE
  -> NEEDS_REVIEW
  -> EXPIRED
  -> DELETED
```

### Match State

```text
STALE (initial)
  -> CALCULATED
  -> STRONG_MATCH (score > 70)
  -> FAILED
```

## 13. Advisor Experience Requirements

The product should sound like a competent career consultant.

Advisor output should answer:

- What changed since last visit?
- Which jobs are worth attention?
- Why are these jobs recommended?
- What skills are missing?
- What evidence already supports the user?
- What should the user do next?

Advisor output should not:

- Overpromise acceptance probability.
- Pretend to know recruiter decisions.
- Recommend impossible jobs without caveat.
- Generate vague motivational text.

## 14. MVP Screen Inventory

### 1. Onboarding

Purpose:

- Upload resume.
- Connect GitHub.
- Set preferences.

Required states:

- Empty
- Uploading
- Uploaded
- Analyzing
- Analysis failed
- Graph ready

### 2. Career Dashboard

Purpose:

- Show advisor summary and next actions.

Sections:

- Advisor summary
- Candidate readiness
- Recommended jobs
- Skill gaps
- Role fit
- Market trend

### 3. Candidate Graph

Purpose:

- Let users inspect what CareerOS believes about them.

Sections:

- Skills
- Evidence
- Projects
- Resume facts
- GitHub facts
- Preferences

### 4. Job Search

Purpose:

- Allow free job discovery.

Controls:

- Keyword search
- Role filters
- Country filters
- Employment type filters
- Remote filters
- Skill filters
- Source filters

### 5. Job Detail

Purpose:

- Explain job fit and enable apply action.

Sections:

- Job description
- Match score
- Matched skills
- Missing skills
- Evidence used
- Apply link

### 6. Advisor Report

Purpose:

- Provide a deeper career analysis.

Sections:

- Summary
- Strong paths
- Weak paths
- Market demand
- Skill priorities
- Suggested weekly actions

## 15. Product Metrics

### Activation

- Resume uploaded
- Resume analyzed successfully
- GitHub connected
- Candidate Graph ready

### Engagement

- Recommended job opened
- Apply link clicked
- Search performed
- Skill gap viewed
- Advisor report opened

### Quality

- Match explanation expanded
- Job hidden as irrelevant
- Skill evidence corrected
- Recommendation saved

### System

- Resume analysis success rate
- GitHub sync success rate
- Job normalization success rate
- Match calculation latency
- Advisor generation latency

## 16. Open Product Decisions

These are intentionally deferred until implementation or user feedback:

- Whether users can manually edit Candidate Graph v1.
- Whether to show numeric acceptance probability.
- Whether saved jobs and application tracking enter MVP.
- Whether resume rewriting is included in Phase 1 or Phase 2.
- Whether to support non-developer roles in MVP beyond taxonomy design.
