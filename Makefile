# Guava Range Parser - Makefile
# ==============================
# Common commands for building, testing, and running the project

.PHONY: help build clean test coverage run-examples install \
        format format-check security pitest errorprone sortpom sortpom-check \
        benchmark benchmark-quick benchmark-save benchmark-compare \
        version-get version-set release release-check require-version

# Default target
help:
	@echo "Guava Range Parser - Available targets:"
	@echo ""
	@echo "  Build & Install:"
	@echo "    make build          - Compile the project"
	@echo "    make install        - Install to local Maven repository"
	@echo "    make clean          - Clean build artifacts"
	@echo ""
	@echo "  Testing:"
	@echo "    make test           - Run unit tests"
	@echo "    make coverage       - Run tests with JaCoCo coverage report"
	@echo "    make pitest         - Run mutation testing with Pitest"
	@echo ""
	@echo "  Examples:"
	@echo "    make run-examples   - Run the examples Spring Boot application"
	@echo ""
	@echo "  Code Quality:"
	@echo "    make format         - Format code with google-java-format"
	@echo "    make format-check   - Check code formatting (CI)"
	@echo "    make errorprone     - Run Error Prone static analysis"
	@echo "    make sortpom        - Sort pom.xml files"
	@echo "    make sortpom-check  - Verify pom.xml sorting (CI)"
	@echo ""
	@echo "  Benchmarks:"
	@echo "    make benchmark         - Run all JMH benchmarks (full run, ~10 min)"
	@echo "    make benchmark-quick   - Run benchmarks with fewer iterations (~2 min)"
	@echo "    make benchmark-save    - Save latest results as a versioned baseline"
	@echo "    make benchmark-compare - Compare latest results against saved baseline"
	@echo "    (benchmark-save and benchmark-compare require python3)"
	@echo ""
	@echo "  Security:"
	@echo "    make security       - Run OWASP Dependency-Check (requires NVD_API_KEY)"
	@echo ""
	@echo "  Release Management:"
	@echo "    make version-get    - Show current project version"
	@echo "    make version-set VERSION=x.y.z - Set new version in all POMs"
	@echo "    make release VERSION=x.y.z     - Complete release: set version, commit, tag, push"
	@echo "    make release-check  - Validate project is ready for release"
	@echo ""

# =============================================================================
# Build & Install
# =============================================================================

build:
	mvn compile -q

install:
	mvn install -q

clean:
	mvn clean -q

# =============================================================================
# Testing
# =============================================================================

test:
	mvn test

coverage:
	mvn test -Pcoverage
	@echo ""
	@echo "Coverage reports generated:"
	@echo "  - guava-range-parser-core/target/site/jacoco/index.html"
	@echo "  - guava-range-parser-jackson/target/site/jacoco/index.html"
	@echo "  - guava-range-parser-jackson3/target/site/jacoco/index.html"
	@echo "  - guava-range-parser-spring/target/site/jacoco/index.html"

pitest:
	mvn test -Ppitest
	@echo ""
	@echo "Mutation testing reports generated in target/pit-reports/"

# =============================================================================
# Examples
# =============================================================================

run-examples:
	cd guava-range-parser-examples && mvn spring-boot:run

# =============================================================================
# Code Quality
# =============================================================================

format:
	mvn com.spotify.fmt:fmt-maven-plugin:format

format-check:
	mvn com.spotify.fmt:fmt-maven-plugin:check

errorprone:
	mvn compile -Perrorprone

sortpom:
	mvn com.github.ekryd.sortpom:sortpom-maven-plugin:sort

sortpom-check:
	mvn validate -Psortpom

# =============================================================================
# Benchmarks
# =============================================================================

benchmark:
	mvn package -pl guava-range-parser-benchmarks -am -q -DskipTests
	java -jar guava-range-parser-benchmarks/target/benchmarks.jar \
		-rf json -rff guava-range-parser-benchmarks/results/latest.json
	@echo ""
	@echo "Results saved to guava-range-parser-benchmarks/results/latest.json"

benchmark-quick:
	mvn package -pl guava-range-parser-benchmarks -am -q -DskipTests
	java -jar guava-range-parser-benchmarks/target/benchmarks.jar -wi 1 -i 3 -f 1 -t 1 \
		-rf json -rff guava-range-parser-benchmarks/results/latest.json
	@echo ""
	@echo "Results saved to guava-range-parser-benchmarks/results/latest.json (quick mode)."

benchmark-save:
	@if [ ! -f guava-range-parser-benchmarks/results/latest.json ]; then \
		echo "No results to save. Run 'make benchmark' first."; \
		exit 1; \
	fi
	@VERSION=$$(mvn help:evaluate -Dexpression=project.version -q -DforceStdout); \
	python3 guava-range-parser-benchmarks/scripts/sanitize.py \
		guava-range-parser-benchmarks/results/latest.json \
		"guava-range-parser-benchmarks/results/baseline-$$VERSION.json"

benchmark-compare:
	@if [ ! -f guava-range-parser-benchmarks/results/latest.json ]; then \
		echo "No latest results. Run 'make benchmark' first."; \
		exit 1; \
	fi
	@BASELINE=$$(ls -t guava-range-parser-benchmarks/results/baseline-*.json 2>/dev/null | head -1); \
	if [ -z "$$BASELINE" ]; then \
		echo "No baseline found. Run 'make benchmark-save' to save one."; \
		exit 1; \
	fi; \
	echo "Comparing latest vs $$BASELINE"; \
	echo ""; \
	python3 guava-range-parser-benchmarks/scripts/compare.py \
		"$$BASELINE" guava-range-parser-benchmarks/results/latest.json

# =============================================================================
# Security
# =============================================================================

security:
ifndef NVD_API_KEY
	$(error NVD_API_KEY is not set. Get one at https://nvd.nist.gov/developers/request-an-api-key)
endif
	mvn verify -Pdev,security -DskipTests "-DnvdApiKey=$(NVD_API_KEY)"
	@echo ""
	@echo "Security report generated in target/dependency-check/"

# =============================================================================
# Release Management
# =============================================================================

version-get:
	@mvn help:evaluate -Dexpression=project.version -q -DforceStdout

# Fails fast when VERSION is missing or is not x.y.z, before any slow step runs.
require-version:
	@if ! echo "$(VERSION)" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$$'; then \
		echo "❌ Error: VERSION must be set as x.y.z (got '$(VERSION)')"; \
		echo "   Usage: make $(firstword $(MAKECMDGOALS)) VERSION=x.y.z"; \
		exit 1; \
	fi

# Sets the version in the README install snippets: every <version> that
# directly follows one of this project's artifactIds.
define set-readme-version
	@perl -0pi -e 's|(<artifactId>guava-range-parser-[a-z0-9-]+</artifactId>\s*<version>)[^<]+|$${1}$(VERSION)|g' README.md
endef

version-set: require-version
	@echo "Setting version to $(VERSION)..."
	@mvn versions:set -DnewVersion=$(VERSION) -DgenerateBackupPoms=false -q
	$(set-readme-version)
	@echo "Version updated successfully to $(VERSION)"
	@echo ""
	@echo "Next steps:"
	@echo "  1. Review changes: git diff pom.xml */pom.xml README.md"
	@echo "  2. Commit: git add pom.xml */pom.xml README.md && git commit -m 'chore: bump version to $(VERSION)'"
	@echo "  3. Tag: git tag v$(VERSION)"
	@echo "  4. Push: git push origin main v$(VERSION)"
	@echo ""
	@echo "Or run: make release VERSION=$(VERSION)"

release-check:
	@echo "Checking if project is ready for release..."
	@echo ""
	@# Check for uncommitted changes
	@if [ -n "$$(git status --porcelain)" ]; then \
		echo "❌ Error: Working directory has uncommitted changes"; \
		git status --short; \
		exit 1; \
	fi
	@echo "✓ Working directory is clean"
	@# Check we're on main branch
	@if [ "$$(git branch --show-current)" != "main" ]; then \
		echo "❌ Error: Not on main branch (currently on $$(git branch --show-current))"; \
		exit 1; \
	fi
	@echo "✓ On main branch"
	@# Check we're up to date with remote
	@git fetch origin main --quiet
	@if [ "$$(git rev-parse HEAD)" != "$$(git rev-parse origin/main)" ]; then \
		echo "❌ Error: Local main is not up to date with origin/main"; \
		echo "   Run: git pull"; \
		exit 1; \
	fi
	@echo "✓ Up to date with origin/main"
	@# Check formatting and POM order, which 'mvn verify' does not cover
	@echo "Checking code formatting and POM order..."
	@mvn com.spotify.fmt:fmt-maven-plugin:check -q
	@mvn validate -Psortpom -q
	@echo "✓ Code is formatted and POMs are sorted"
	@# Run tests
	@echo "Running tests..."
	@mvn clean verify -q
	@echo "✓ All tests passed"
	@echo ""
	@echo "✅ Project is ready for release!"

release: require-version release-check
	@echo ""
	@echo "🚀 Starting release process for version $(VERSION)..."
	@echo ""
	@# Set version
	@echo "1/5 Setting version to $(VERSION)..."
	@mvn versions:set -DnewVersion=$(VERSION) -DgenerateBackupPoms=false -q
	$(set-readme-version)
	@echo "    ✓ Version updated in all POMs and the README"
	@# Stage changes
	@echo "2/5 Staging changes..."
	@git add pom.xml */pom.xml README.md
	@echo "    ✓ POM files and README staged"
	@# Commit
	@echo "3/5 Creating commit..."
	@git commit -m "chore: bump version to $(VERSION)" --quiet
	@echo "    ✓ Commit created"
	@# Create tag
	@echo "4/5 Creating tag v$(VERSION)..."
	@if git rev-parse v$(VERSION) >/dev/null 2>&1; then \
		echo "    ⚠️  Tag v$(VERSION) already exists locally, skipping..."; \
	else \
		git tag v$(VERSION); \
		echo "    ✓ Tag v$(VERSION) created"; \
	fi
	@# Push to remote
	@echo "5/5 Pushing to remote..."
	@git push origin main v$(VERSION)
	@echo "    ✓ Pushed to origin"
	@echo ""
	@echo "✅ Release $(VERSION) completed successfully!"
	@echo ""
	@echo "GitHub Release will be created automatically by CI/CD pipeline."
	@echo "Check: https://github.com/neewrobert/guava-range-parser/releases"
