# Job Sources

This page defines where CareerOS collects jobs from.

Detailed source contracts are in:

`docs/specs/14_Job_Source_API_And_Web_Collection_Spec.md`

## MVP Sources

### Greenhouse

- Use official Job Board API.
- No auth required for GET job board endpoints.
- Needs company board token seed list.
- First collector to implement.

### Saramin

- Use official Job Search API after application approval.
- Requires access-key.
- Use JSON response.
- Korean source for domestic jobs.

### Lever

- Conditional.
- Official API requires auth.
- Use only with API key or approved public route.

### Ashby

- Conditional.
- Requires API key and jobsRead permission.
- Always call with `listedOnly=true` for public display.

## Deferred Sources

- LinkedIn: partner-restricted, do not crawl.
- Wanted: defer until API/ToS review.
- JobKorea: defer until API/ToS review.
- JobPlanet: defer until API/ToS review.
- Indeed: defer until API/ToS review.

## Crawling Rule

No source can be crawled unless:

- official API is unavailable,
- ToS/robots review is complete,
- rate limits are defined,
- source-specific kill switch exists,
- source-specific wiki page is added.
