import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from './AuthContext'
import WaitingScreen from '../features/subscription/WaitingScreen'
import { useSubscription } from '../hooks/useSubscription'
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

/**
 * A new signup that is still waiting for approval sees only the waiting screen, not an app full of pages that
 * would all refuse them. Only an owner of one business with no shop can be in that spot, so nobody else pays for
 * the extra request. Convenience only: the server refuses a waiting client's requests regardless.
 */
export function RequireApproved() {
    const { me, isPlatformAdmin, shops } = useAuth()
    const business = !isPlatformAdmin && shops.length === 0 && me.businesses.length === 1 ? me.businesses[0] : null
    const { data, loading, reload } = useSubscription(business?.id)

    if (!business) return <Outlet />
    if (!data && loading) return <Spinner className="min-h-dvh items-center" size="lg" />
    if (data?.state === 'PENDING') return <WaitingScreen business={business} checking={loading} onCheck={reload} />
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
