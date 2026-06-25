# CareerOS Git & Commit Conventions

This guide defines how to write commit messages and format Git history in the CareerOS project.

---

## 1. Commit Message Format

Use **Conventional Commits** for all commits:

```text
<type>(<scope>): <subject>

[optional body]

[optional footer(s)]
```

### Types
- `feat`: A new feature
- `fix`: A bug fix
- `docs`: Documentation only changes
- `style`: Changes that do not affect the meaning of the code (white-space, formatting, missing semi-colons, etc)
- `refactor`: A code change that neither fixes a bug nor adds a feature
- `perf`: A code change that improves performance
- `test`: Adding missing tests or correcting existing tests
- `chore`: Changes to the build process or auxiliary tools and libraries such as documentation generation

---

## 2. Commit Rules
- **No Co-Authored-By:** Do not add `Co-Authored-By` lines.
- **Atomic Commits:** Keep commits atomic, separating refactorings from functional additions.
