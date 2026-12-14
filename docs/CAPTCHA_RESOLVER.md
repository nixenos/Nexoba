# 4chan Captcha Resolver

Nexoba ports the complete 4chan captcha resolution architecture from [Chance](https://github.com/moffatman/chance) into Kotlin, supporting both modern `/solve2` task captchas and legacy text + slider captchas.

## Components

| Class | Responsibility |
| --- | --- |
| `LoadChan4CaptchaUseCase` | Fetches 4chan `get_captcha` JSON, decodes `img`, `bg`, `bg_width`, `mpcd` flags, and forwards `ticket_resp` hCaptcha tokens. |
| `Chan4CaptchaImageAligner` | Pure-Kotlin port of Chance's `_alignImage` algorithm for aligning foreground text cutouts against background strips via horizontal cross-correlation. |
| `Chan4CloudCaptchaSolver` | HTTP client for `/solve2` (modern multi-task grid/letter), `/solve` (legacy PNG + slider), and opt-in `/json.php` contribution uploads. |
| `Chan4CaptchaOrchestrator` | Coordinates cache lookup, local alignment, cloud solving, confidence gating, and fallback to interactive UI. |
| `Chan4CaptchaReuseCache` | Retains unsolved/WIP and valid solved tokens (respecting TTL) across retries and thread switches. |
| `Chan4SpamFilterDelayTracker` | Tracks 4chan post-delay cooldowns to prevent burning freshly solved captchas during spam-filter windows. |
| `Chan4HCaptchaWebViewTask` | Escalates `mpcd` hCaptcha challenges to an interactive WebView to obtain a fresh `ticket_resp`. |

## Solving Flow

1. **Reuse Check**: `Chan4CaptchaOrchestrator` checks `Chan4CaptchaReuseCache` for a non-expired cached solution for the target board/thread.
2. **Challenge Fetch**: Calls `LoadChan4CaptchaUseCase`.
   - If 4chan returns `mpcd` / hCaptcha block, escalates to `Chan4HCaptchaWebViewTask` to acquire a `ticket_resp` token and retries.
3. **Consent & Opt-In Cloud Solving**:
   - Cloud solving is **strictly opt-in** (`CloudCaptchaSolverConsent.Unasked` prompts the user inside `Chan4CaptchaLayout` before sending any challenge image).
   - Default endpoint is `https://captcha.chance.surf`, customizable in **Settings → Captcha solvers**.
4. **Confident Headless Auto-Solve vs. Interactive Pre-Fill**:
   - In `ReplyLayoutViewModel`, if cloud solving is enabled and the returned confidence meets the configured threshold, the reply submits headlessly without popping the captcha dialog.
   - If confidence is below threshold (or cloud solving is disabled), `Chan4CaptchaLayout` opens with pre-filled answers and slider offset (computed locally via `Chan4CaptchaImageAligner`) ready for quick human verification.
5. **Opt-In Contribution**:
   - If the user explicitly opts in to captcha dataset contribution, `PostingServiceDelegate` uploads the human-verified solution to `/json.php` **only after 4chan confirms the post succeeded**.

## Settings

Configured under **Settings → Captcha solvers** (`CaptchaSolversSettingsScreenBuilder`):
- **Enable 4chan cloud captcha solver** (`chan4CloudCaptchaSolverEnabled`)
- **Cloud solver base URL** (`chan4CloudCaptchaSolverUrl`, default `https://captcha.chance.surf`)
- **Headless auto-solve on high confidence** (`chan4CloudCaptchaHeadlessAutoSolve`)
- **Confidence threshold** (`chan4CloudCaptchaConfidenceThreshold`)
- **Contribute verified solutions after posting** (`chan4CloudCaptchaContributeSolutions`, default `false`)

## Verification

Unit tests covering slider alignment and cloud solver JSON/multipart handling:
- `Chan4CaptchaImageAlignerTest`
- `Chan4CloudCaptchaSolverTest`
