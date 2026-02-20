# Admin-Panel Code Review

## Context

This is a code review of the `admin-panel` module — a React 19 + TypeScript SPA for managing the Virtual Secretary system. The panel covers tenant configuration, call history, appointments, and a knowledge base. The review covers architecture, security, code quality, performance, and E2E test quality.

---

## Technology Stack

| Layer | Technology |
|---|---|
| Framework | React 19, TypeScript 5.9 |
| Routing | React Router 6 |
| Server state | TanStack React Query 5 |
| Client state | Zustand 4 |
| HTTP | Axios 1.13 |
| Forms | React Hook Form 7 + Zod 3 |
| Styling | Tailwind CSS 3 |
| Build | Vite 7 |
| Testing | Playwright 1.53 (E2E only) |

---

## Security Issues

### HIGH: API Key Stored in Plaintext localStorage
- **Files**: `src/store/authStore.ts`, `src/api/client.ts:19`, `src/features/auth/LoginPage.tsx:23`
- API key persisted in localStorage in plaintext via Zustand `persist` middleware
- Accessible to XSS attacks, browser extensions, DevTools
- Axios interceptor also reads from localStorage directly, bypassing Zustand
- **Fix**: Use `httpOnly` cookies or at minimum remove the direct `localStorage.setItem()` calls in `LoginPage.tsx` (Zustand persist already handles it — double-write is both redundant and a source of sync bugs)

### HIGH: Demo API Key Hardcoded in Production UI
- **File**: `src/features/auth/LoginPage.tsx:82`
- `"For demo purposes, use: sk_demo_12345"` exposed to all users
- Reveals the format of real API keys
- **Fix**: Gate behind `import.meta.env.DEV` check or remove entirely

### MEDIUM: No Audio Recording URL Validation
- **File**: `src/components/calls/AudioPlayer.tsx:20`
- `recordingUrl` from API passed directly to `<source src>` without validation
- Potential for `javascript:` or `file://` URIs if API is compromised
- **Fix**: Validate with `new URL(url)` and whitelist `https:` protocol

### MEDIUM: Hardcoded Test Credentials in E2E Tests
- **Files**: All `e2e/*.spec.ts` files, line ~3
- `process.env.TEST_API_KEY || 'sk_demo_12345'` — fallback is never safe
- **Fix**: Require env var, throw if absent: `if (!process.env.TEST_API_KEY) throw new Error(...)`

---

## Code Quality Issues

### MEDIUM: No Error Boundary
- **File**: `src/App.tsx`
- No `<ErrorBoundary>` wrapping routes
- A runtime error in any component shows a blank white page
- **Fix**: Add `react-error-boundary` (or custom class component) at app root and around route outlets

### MEDIUM: Silent, Generic Error Messages
- **Files**: `src/components/tenant/CompanyDetailsSection.tsx:46-48`, `src/components/appointments/AppointmentDetailModal.tsx:29-31`, and others
- All catch blocks show the same generic toast message regardless of error type (network, auth, validation)
- **Fix**: Inspect `axios.isAxiosError(error)` and use `error.response?.data?.message` for server-side messages; `console.error` in dev for debuggability

### MEDIUM: Unsafe `as any` Type Assertions
- **File**: `src/components/tenant/BusinessHoursEditor.tsx:25,51`
- `useState<Record<DayOfWeek, string | undefined>>({} as any)` and `setErrors(newErrors as any)`
- Defeats TypeScript's purpose; can hide real type errors
- **Fix**: Use `{} as Partial<Record<DayOfWeek, string>>` as initial value — no cast needed

### LOW: Duplicate `formatDuration()` Function
- **Files**: `src/features/calls/CallsPage.tsx` and `src/components/calls/CallDetailModal.tsx`
- Same function defined twice
- **Fix**: Move to `src/lib/utils.ts` alongside the existing `cn()` utility

### LOW: Dual Auth State Storage (Redundant)
- `LoginPage.tsx` calls `localStorage.setItem('apiKey', ...)` manually
- Zustand's `persist` middleware already handles this automatically
- The duplicate write creates a risk of desync (logout clears Zustand state but LoginPage code might leave stale keys)
- **Fix**: Remove manual `localStorage` calls in `LoginPage.tsx`; let Zustand persist handle it exclusively

### LOW: No Query Key Factory
- Query keys are hardcoded strings scattered across hooks: `['calls', params]`, `['calls', 'statistics']`
- **Fix**: Centralize in a `queryKeys` object in `src/api/queryKeys.ts`:
  ```ts
  export const queryKeys = {
    calls: { list: (p) => ['calls', p], statistics: ['calls', 'statistics'] },
    ...
  }
  ```

### LOW: Missing Loading State During Filter Changes
- **Files**: `src/features/calls/CallsPage.tsx`, `src/features/appointments/AppointmentsPage.tsx`
- No loading indicator shown when filters change (React Query returns stale data until refresh completes)
- **Fix**: Use `isFetching` (not just `isLoading`) to show overlay spinner

---

## Performance Issues

### LOW: `date-fns` for Trivial Formatting
- Only `format()` used in two places; adds ~70KB to bundle
- **Fix**: Replace with native `toLocaleDateString()`/`toLocaleTimeString()` with `{ locale }` options

### LOW: No Route-Level Code Splitting
- All pages bundled together
- **Fix**: Wrap page imports in `React.lazy()` + `<Suspense>`

### LOW: No `React.memo` on Card Components
- Knowledge entry cards and call rows re-render on any page state change
- **Fix**: Wrap list item components in `React.memo`

---

## E2E Test Quality Issues

### MEDIUM: Fragile Conditional Visibility Checks
- **File**: `e2e/calls.spec.ts:22-28`
- `if (await statusFilter.isVisible())` — silently skips assertion if element missing
- Creates false-positive tests
- **Fix**: Assert element exists; use `expect(statusFilter).toBeVisible()`

### MEDIUM: Auth Fixture Not Used Consistently
- An `authenticatedPage` fixture exists in `e2e/fixtures/auth.fixture.ts`
- Most tests still repeat raw `page.goto('/login') → fill → click → waitForURL` sequences
- **Fix**: All specs that require auth should use `test.extend({ authenticatedPage })` pattern

### LOW: Hardcoded `waitForTimeout` Calls
- **File**: `e2e/calls.spec.ts:56`
- `await page.waitForTimeout(500)` is a code smell — flaky under load
- **Fix**: Replace with `page.waitForResponse()` or `page.waitForSelector()`

### LOW: Mock Data Type Mismatch
- **File**: `e2e/tenant.spec.ts:13-19`
- Fixture uses `isOpen: true` but API type (`api/types.ts`) has `closed: boolean`
- Tests pass with wrong data
- **Fix**: Import and use actual TypeScript types in fixtures

### LOW: No Test Data Cleanup
- E2E tests create knowledge entries / appointments but don't clean up in `afterEach`
- Tests can interfere with each other on repeated runs
- **Fix**: Track created IDs and delete via API in `afterEach`

---

## Positive Findings

- Strong TypeScript configuration (strict mode)
- React Query used correctly: query invalidation on mutation success, `enabled` guards
- Zod schemas for all form validation with separate schema files
- No `dangerouslySetInnerHTML` usage — XSS risk is low
- Proper ARIA attributes on modals and interactive elements
- Axios interceptor handles 401 → logout automatically
- `ProtectedRoute` implemented correctly
- No `console.log` calls left in production code
- Custom UI component library is well-structured and consistent

---

## Priority Summary

| Priority | Issue | Files |
|---|---|---|
| 🔴 High | API key in plaintext localStorage | `authStore.ts`, `client.ts`, `LoginPage.tsx` |
| 🔴 High | Demo key hardcoded in UI | `LoginPage.tsx:82` |
| 🟠 Medium | No error boundary | `App.tsx` |
| 🟠 Medium | Generic silent error handling | Multiple components |
| 🟠 Medium | Fragile E2E tests (conditional checks) | `e2e/calls.spec.ts` |
| 🟠 Medium | Audio URL not validated | `AudioPlayer.tsx` |
| 🟡 Low | `as any` assertions | `BusinessHoursEditor.tsx` |
| 🟡 Low | Duplicate `formatDuration` | `CallsPage.tsx`, `CallDetailModal.tsx` |
| 🟡 Low | Redundant localStorage writes | `LoginPage.tsx` |
| 🟡 Low | Auth fixture unused in tests | `e2e/*.spec.ts` |
| 🟡 Low | `date-fns` bundle weight | `package.json` |
| 🟡 Low | No query key factory | Hooks directory |
