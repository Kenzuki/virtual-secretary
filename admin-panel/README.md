# Virtual Secretary Admin Panel

React + TypeScript admin interface for managing Virtual Secretary tenants, calls, and knowledge base.

## Tech Stack

- **React 18** with TypeScript
- **Vite 7** for dev server and build
- **TailwindCSS 3** for styling
- **shadcn/ui** for UI components
- **React Router 6** for routing
- **TanStack Query 5** for data fetching
- **Zustand 4** for state management
- **Axios** for HTTP requests

## Prerequisites

- Node.js 20.17+
- Backend API running on `http://localhost:8080`

## Development

### Install dependencies

```bash
npm install
```

### Start dev server

```bash
npm run dev
```

The admin panel will be available at http://localhost:3000

### API Proxy

The Vite dev server is configured to proxy API requests:
- `/api/*` → `http://localhost:8080/api/*`
- `/actuator/*` → `http://localhost:8080/actuator/*`

This avoids CORS issues during development.

## Authentication

The admin panel uses API key authentication via the `X-API-Key` header.

**Demo credentials:**
- API Key: `sk_demo_12345`

On login, the API key is:
1. Stored in localStorage
2. Added to all API requests via Axios interceptor
3. Validated by fetching tenant configuration

## Project Structure

```
src/
├── api/                    # API client and types
│   ├── client.ts          # Axios instance with auth
│   ├── types.ts           # TypeScript DTOs
│   └── endpoints/         # API endpoint functions
├── components/
│   ├── layout/            # DashboardLayout
│   └── ProtectedRoute.tsx # Auth guard
├── features/              # Feature modules
│   ├── auth/              # Login page
│   ├── dashboard/         # Dashboard overview
│   ├── tenants/           # Tenant settings
│   ├── calls/             # Call history
│   └── knowledge/         # Knowledge base
├── hooks/
│   └── queries/           # TanStack Query hooks
├── store/
│   └── authStore.ts       # Zustand auth state
└── App.tsx                # Router setup
```

## Available Pages

- `/login` - API key authentication
- `/dashboard` - Overview with statistics
- `/tenants` - Tenant configuration
- `/calls` - Call history with pagination
- `/knowledge` - Knowledge base entries

## Build for Production

```bash
npm run build
```

The built files will be in the `dist/` directory.

## Future Enhancements (Stage 13)

- Tenant configuration editing
- Knowledge base CRUD operations
- Call recording playback
- Real-time call monitoring
- Calendar integration UI
- Advanced filtering and search
