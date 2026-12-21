import { CircleAlert, Clock, Lock } from 'lucide-react'
import { useAuth } from '../../auth/AuthContext'
import { useSubscription } from '../../hooks/useSubscription'
import { subscriptionBanner } from '../../lib/subscription'

const STYLES = {
    info: { box: 'border-forest-600/20 bg-forest-50 text-forest-800', icon: Clock },
    warn: { box: 'border-brass-500/40 bg-brass-500/10 text-ink', icon: CircleAlert },
    stop: { box: 'border-ledger/20 bg-ledger-50 text-ledger-700', icon: Lock },
}

/** Where the client's subscription stands, at the top of every page. Says nothing while all is well. */
export default function SubscriptionBanner() {
    const { me, isOwner, selectedShop } = useAuth()
    const businessId = selectedShop?.businessId ?? me.businesses[0]?.id
    const ownsIt = isOwner && me.businesses.some((b) => b.id === businessId)
    const { data } = useSubscription(businessId)

    const banner = subscriptionBanner(data, ownsIt)
    if (!banner) return null
    const { box, icon: Icon } = STYLES[banner.tone]

    return (
        <div role={banner.tone === 'stop' ? 'alert' : 'status'}
             className={`no-print mb-6 flex gap-3 rounded-xl border px-4 py-3 text-sm ${box}`}>
            <Icon className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
            <div className="min-w-0">
                <p className="font-semibold">{banner.title}</p>
                <p className="mt-0.5">{banner.text}</p>
            </div>
        </div>
    )
}
