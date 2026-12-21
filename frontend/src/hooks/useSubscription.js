import { useEffect } from 'react'
import { SUBSCRIPTION_EVENT } from '../lib/subscription'
import { useGet } from './useGet'

/** A business's subscription, as its own owner and cashiers see it. Reloads when the server refuses for subscription reasons. */
export function useSubscription(businessId) {
    const result = useGet(businessId ? `/businesses/${businessId}/subscription` : null)
    const { reload } = result

    useEffect(() => {
        window.addEventListener(SUBSCRIPTION_EVENT, reload)
        return () => window.removeEventListener(SUBSCRIPTION_EVENT, reload)
    }, [reload])

    return result
}
