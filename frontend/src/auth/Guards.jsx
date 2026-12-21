import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from './AuthContext'
import Spinner from '../ui/Spinner'

const FORCED_PATH = '/account/password-required'

export function RequireAuth() {
    const { me, loading } = useAuth()
    const location = useLocation()

    if (loading) {
        return <Spinner className="min-h-dvh items-center" size="lg" />
    }
    if (!me) return <Navigate to="/login" replace state={{ from: location }} />

    // A temporary password must be replaced before anything else. The server enforces this too.
    if (me.user.mustChangePassword && location.pathname !== FORCED_PATH) return <Navigate to={FORCED_PATH} replace />
    if (!me.user.mustChangePassword && location.pathname === FORCED_PATH) return <Navigate to="/" replace />
    return <Outlet />
}



// Convenience only: the server enforces owner-only endpoints regardless of what the UI shows.
export function RequireOwner() {
    const { isOwner } = useAuth()
    return isOwner ? <Outlet /> : <Navigate to="/" replace />
}

// Convenience only: every platform endpoint checks the caller is a platform admin.
export function RequirePlatformAdmin() {
    const { isPlatformAdmin } = useAuth()
    return isPlatformAdmin ? <Outlet /> : <Navigate to="/" replace />
}
