import { useEffect, useState, type ChangeEvent, type FormEvent } from 'react'

type Role = 'CUSTOMER' | 'RESTAURANT' | 'ADMIN'

type UserSummary = {
  id: string
  name: string
  email: string
  role: Role
  city: string
  restaurantName: string | null
  address: string | null
}

type AuthResponse = {
  token: string
  user: UserSummary
}

type Session = {
  token: string
  user: UserSummary
}

type Offer = {
  id: string
  restaurantId: string
  restaurantName: string
  title: string
  description: string | null
  originalPrice: number
  discountedPrice: number
  quantityAvailable: number
  pickupStart: string
  pickupEnd: string
  city: string
  status: string
}

type OfferPage = {
  content: Offer[]
  totalElements: number
}

type Reservation = {
  id: string
  offerTitle: string
  restaurantName: string
  customerName: string
  quantity: number
  totalPrice: number
  status: string
  pickupCode: string
  createdAt: string
}

type ApiOptions = {
  token?: string
  method?: 'GET' | 'POST'
  body?: unknown
}

type OfferForm = {
  title: string
  description: string
  originalPrice: string
  discountedPrice: string
  quantityAvailable: string
  pickupStart: string
  pickupEnd: string
  city: string
  latitude: string
  longitude: string
}

const initialOfferForm: OfferForm = {
  title: '',
  description: '',
  originalPrice: '12.50',
  discountedPrice: '5.00',
  quantityAvailable: '5',
  pickupStart: '',
  pickupEnd: '',
  city: 'Pune',
  latitude: '18.5204',
  longitude: '73.8567',
}

async function apiRequest<T>(path: string, options: ApiOptions = {}): Promise<T> {
  const headers = new Headers({ Accept: 'application/json' })
  if (options.body !== undefined) {
    headers.set('Content-Type', 'application/json')
  }
  if (options.token) {
    headers.set('Authorization', `Bearer ${options.token}`)
  }

  const response = await fetch(path, {
    method: options.method ?? 'GET',
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  })
  const responseText = await response.text()
  let payload: unknown = null

  if (responseText) {
    try {
      payload = JSON.parse(responseText) as unknown
    } catch {
      if (response.ok) {
        throw new Error('The server returned an invalid response.')
      }
    }
  }

  if (!response.ok) {
    throw new Error(readApiError(payload, response.status))
  }
  return payload as T
}

function readApiError(payload: unknown, status: number): string {
  if (typeof payload === 'object' && payload !== null) {
    const body = payload as { message?: unknown; error?: unknown }
    if (typeof body.message === 'string') {
      return body.message
    }
    if (typeof body.error === 'string') {
      return body.error
    }
  }
  return `Request failed with status ${status}.`
}

function messageFrom(error: unknown): string {
  return error instanceof Error ? error.message : 'Something went wrong. Please try again.'
}

function formatPrice(value: number): string {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(value)
}

function formatPickup(value: string): string {
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat('en-IN', {
        day: 'numeric',
        month: 'short',
        hour: 'numeric',
        minute: '2-digit',
      }).format(date)
}

function App() {
  const [session, setSession] = useState<Session | null>(null)
  const [authMode, setAuthMode] = useState<'login' | 'register'>('login')
  const [registerRole, setRegisterRole] = useState<'CUSTOMER' | 'RESTAURANT'>('CUSTOMER')
  const [offers, setOffers] = useState<Offer[]>([])
  const [reservations, setReservations] = useState<Reservation[]>([])
  const [cityInput, setCityInput] = useState('Pune')
  const [activeCity, setActiveCity] = useState('Pune')
  const [offerForm, setOfferForm] = useState<OfferForm>(initialOfferForm)
  const [offerRefresh, setOfferRefresh] = useState(0)
  const [reservationRefresh, setReservationRefresh] = useState(0)
  const [loadingOffers, setLoadingOffers] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  useEffect(() => {
    let active = true
    setLoadingOffers(true)
    const query = activeCity ? `?city=${encodeURIComponent(activeCity)}` : ''

    void apiRequest<OfferPage>(`/api/offers${query}`)
      .then((page) => {
        if (active) {
          setOffers(page.content)
        }
      })
      .catch((requestError: unknown) => {
        if (active) {
          setError(messageFrom(requestError))
        }
      })
      .finally(() => {
        if (active) {
          setLoadingOffers(false)
        }
      })

    return () => {
      active = false
    }
  }, [activeCity, offerRefresh])

  useEffect(() => {
    let active = true

    if (!session || session.user.role === 'ADMIN') {
      setReservations([])
      return () => {
        active = false
      }
    }

    const endpoint = session.user.role === 'RESTAURANT'
      ? '/api/reservations/restaurant'
      : '/api/reservations/mine'

    void apiRequest<Reservation[]>(endpoint, { token: session.token })
      .then((items) => {
        if (active) {
          setReservations(items)
        }
      })
      .catch((requestError: unknown) => {
        if (active) {
          setError(messageFrom(requestError))
        }
      })

    return () => {
      active = false
    }
  }, [session, reservationRefresh])

  function clearFeedback() {
    setError('')
    setNotice('')
  }

  async function submitAuth(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    clearFeedback()
    setSubmitting(true)

    const form = new FormData(event.currentTarget)
    const email = String(form.get('email') ?? '').trim()
    const password = String(form.get('password') ?? '')

    try {
      if (authMode === 'register') {
        const role = form.get('role') === 'RESTAURANT' ? 'RESTAURANT' : 'CUSTOMER'
        const name = String(form.get('name') ?? '').trim()
        const city = String(form.get('city') ?? '').trim()
        const restaurantName = String(form.get('restaurantName') ?? '').trim()
        const address = String(form.get('address') ?? '').trim()

        await apiRequest<UserSummary>('/api/auth/register', {
          method: 'POST',
          body: {
            name,
            email,
            password,
            role,
            city,
            restaurantName: role === 'RESTAURANT' ? restaurantName : undefined,
            address: role === 'RESTAURANT' ? address : undefined,
          },
        })
      }

      const login = await apiRequest<AuthResponse>('/api/auth/login', {
        method: 'POST',
        body: { email, password },
      })
      setSession({ token: login.token, user: login.user })
      setNotice(`Welcome, ${login.user.name}.`)
    } catch (requestError) {
      setError(messageFrom(requestError))
    } finally {
      setSubmitting(false)
    }
  }

  async function createOffer(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!session) {
      return
    }

    clearFeedback()
    setSubmitting(true)
    try {
      await apiRequest<Offer>('/api/offers', {
        method: 'POST',
        token: session.token,
        body: {
          ...offerForm,
          originalPrice: Number(offerForm.originalPrice),
          discountedPrice: Number(offerForm.discountedPrice),
          quantityAvailable: Number(offerForm.quantityAvailable),
          latitude: Number(offerForm.latitude),
          longitude: Number(offerForm.longitude),
        },
      })
      setNotice('Your offer is live. Thanks for rescuing good food.')
      setOfferForm(initialOfferForm)
      setOfferRefresh((value) => value + 1)
    } catch (requestError) {
      setError(messageFrom(requestError))
    } finally {
      setSubmitting(false)
    }
  }

  async function reserveOffer(offer: Offer) {
    if (!session) {
      setError('Sign in as a customer to reserve a meal.')
      return
    }

    clearFeedback()
    setSubmitting(true)
    try {
      const reservation = await apiRequest<Reservation>('/api/reservations', {
        method: 'POST',
        token: session.token,
        body: { offerId: offer.id, quantity: 1 },
      })
      setNotice(`Reserved! Your pickup code is ${reservation.pickupCode}.`)
      setReservationRefresh((value) => value + 1)
      setOfferRefresh((value) => value + 1)
    } catch (requestError) {
      setError(messageFrom(requestError))
    } finally {
      setSubmitting(false)
    }
  }

  async function collectReservation(reservation: Reservation) {
    if (!session) {
      return
    }

    clearFeedback()
    setSubmitting(true)
    try {
      await apiRequest<Reservation>(`/api/reservations/${reservation.id}/collect`, {
        method: 'POST',
        token: session.token,
        body: { pickupCode: reservation.pickupCode },
      })
      setNotice(`Pickup confirmed for ${reservation.offerTitle}.`)
      setReservationRefresh((value) => value + 1)
    } catch (requestError) {
      setError(messageFrom(requestError))
    } finally {
      setSubmitting(false)
    }
  }

  async function cancelReservation(reservation: Reservation) {
    if (!session) {
      return
    }

    clearFeedback()
    setSubmitting(true)
    try {
      await apiRequest<Reservation>(`/api/reservations/${reservation.id}/cancel`, {
        method: 'POST',
        token: session.token,
      })
      setNotice(`Reservation for ${reservation.offerTitle} was cancelled.`)
      setReservationRefresh((value) => value + 1)
      setOfferRefresh((value) => value + 1)
    } catch (requestError) {
      setError(messageFrom(requestError))
    } finally {
      setSubmitting(false)
    }
  }

  function updateOfferForm(event: ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) {
    const { name, value } = event.currentTarget
    setOfferForm((current) => ({ ...current, [name]: value }))
  }

  function logout() {
    setSession(null)
    setReservations([])
    setNotice('You have signed out.')
    setError('')
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="#" aria-label="Food Rescue home">
          <span className="brand-mark">F</span>
          <span>food<span className="brand-light">rescue</span></span>
        </a>
        <nav className="top-nav" aria-label="Main navigation">
          <a href="#marketplace">Explore meals</a>
          <a href="#activity">My activity</a>
        </nav>
        <div className="top-account">
          {session ? (
            <>
              <span className="account-name">{session.user.name}</span>
              <button className="button button-quiet" onClick={logout}>Sign out</button>
            </>
          ) : (
            <a className="button button-dark button-small" href="#account">Sign in</a>
          )}
        </div>
      </header>

      <main>
        <section className="hero">
          <div className="hero-copy">
            <p className="eyebrow"><span className="eyebrow-dot" /> GOOD FOOD. BETTER TOMORROW.</p>
            <h1>Give good food<br /><em>another chance.</em></h1>
            <p className="hero-description">
              Discover fresh surplus meals from neighbourhood kitchens.
              Save money, reduce waste, and make dinner count.
            </p>
            <a className="button button-light" href="#marketplace">Explore nearby meals <span aria-hidden="true">-&gt;</span></a>
          </div>
          <div className="hero-art" aria-label="Illustration of rescued meals">
            <div className="sun-disc" />
            <div className="plate plate-back" />
            <div className="plate plate-front">
              <span className="food food-one" />
              <span className="food food-two" />
              <span className="food food-three" />
              <span className="food food-four" />
              <span className="food food-five" />
            </div>
            <div className="hero-note"><strong>Good food,</strong><br />still full of possibility.</div>
            <div className="hero-stat"><span>01</span> browse <b>/</b> reserve <b>/</b> enjoy</div>
          </div>
        </section>

        <section className="content-wrap" id="marketplace">
          <div className="section-heading">
            <div>
              <p className="eyebrow eyebrow-dark">THE MARKETPLACE</p>
              <h2>Meals worth rescuing<span className="heading-period">.</span></h2>
              <p className="section-subtitle">A little less waste. A lot more delicious.</p>
            </div>
            <form
              className="search-form"
              onSubmit={(event) => {
                event.preventDefault()
                setActiveCity(cityInput.trim())
                clearFeedback()
              }}
            >
              <label htmlFor="city-search">YOUR NEIGHBOURHOOD</label>
              <div className="search-row">
                <input
                  id="city-search"
                  value={cityInput}
                  onChange={(event) => setCityInput(event.currentTarget.value)}
                  placeholder="Search by city"
                />
                <button className="button button-dark button-small" type="submit">Search</button>
              </div>
            </form>
          </div>

          {error && <div className="feedback feedback-error" role="alert">{error}</div>}
          {notice && <div className="feedback feedback-success" role="status">{notice}</div>}

          <div className="market-layout">
            <div className="market-main">
              <div className="results-row">
                <span>{activeCity ? `Fresh finds in ${activeCity}` : 'Fresh finds near you'}</span>
                <span className="results-count">{offers.length} {offers.length === 1 ? 'meal' : 'meals'}</span>
              </div>

              {loadingOffers ? (
                <div className="empty-state">Finding fresh offers...</div>
              ) : offers.length === 0 ? (
                <div className="empty-state">
                  <span className="empty-icon">+</span>
                  <h3>No meals in this search just yet</h3>
                  <p>Try another city or check back soon for new offers.</p>
                </div>
              ) : (
                <div className="offer-grid">
                  {offers.map((offer) => (
                    <article className="offer-card" key={offer.id}>
                      <div className="offer-card-top">
                        <span className="offer-tag">{offer.status.toLowerCase()}</span>
                        <span className="quantity-tag">{offer.quantityAvailable} left</span>
                      </div>
                      <div className="meal-art" aria-hidden="true">
                        <span className="meal-plate" />
                        <span className="meal-leaf meal-leaf-one" />
                        <span className="meal-leaf meal-leaf-two" />
                        <span className="meal-tomato" />
                      </div>
                      <div className="offer-copy">
                        <p className="offer-restaurant">{offer.restaurantName} <span>·</span> {offer.city}</p>
                        <h3>{offer.title}</h3>
                        <p className="offer-description">{offer.description || 'A fresh surplus meal, ready for pickup.'}</p>
                        <div className="pickup-window">
                          <span className="pickup-icon" aria-hidden="true">P</span>
                          Pickup {formatPickup(offer.pickupStart)} - {formatPickup(offer.pickupEnd)}
                        </div>
                        <div className="offer-footer">
                          <div className="price-line">
                            <strong>{formatPrice(offer.discountedPrice)}</strong>
                            <del>{formatPrice(offer.originalPrice)}</del>
                          </div>
                          <button
                            className="button button-green button-small"
                            onClick={() => void reserveOffer(offer)}
                            disabled={submitting || !session || session.user.role !== 'CUSTOMER' || offer.quantityAvailable < 1}
                          >
                            {!session ? 'Sign in to reserve' : session.user.role === 'CUSTOMER' ? 'Reserve' : 'Customer reserve'}
                          </button>
                        </div>
                      </div>
                    </article>
                  ))}
                </div>
              )}
            </div>

            <aside className="side-column">
              <section className="side-card" id="account">
                {session ? (
                  <div className="profile-card">
                    <p className="eyebrow eyebrow-dark">YOUR FOOD RESCUE ACCOUNT</p>
                    <div className="profile-avatar">{session.user.name.slice(0, 1).toUpperCase()}</div>
                    <h3>{session.user.name}</h3>
                    <p className="profile-email">{session.user.email}</p>
                    <span className="role-pill">{session.user.role.toLowerCase()}</span>
                    <p className="profile-city">{session.user.city}</p>
                    {session.user.role === 'ADMIN' && (
                      <p className="role-note">Admin account signed in. Marketplace actions are available to customer and restaurant accounts.</p>
                    )}
                  </div>
                ) : (
                  <div>
                    <div className="side-card-heading">
                      <p className="eyebrow eyebrow-dark">{authMode === 'login' ? 'WELCOME BACK' : 'JOIN THE TABLE'}</p>
                      <h3>{authMode === 'login' ? 'Sign in to rescue.' : 'Make an account.'}</h3>
                    </div>
                    <div className="auth-tabs" role="tablist" aria-label="Account action">
                      <button
                        type="button"
                        role="tab"
                        aria-selected={authMode === 'login'}
                        className={authMode === 'login' ? 'auth-tab active' : 'auth-tab'}
                        onClick={() => { setAuthMode('login'); clearFeedback() }}
                      >
                        Sign in
                      </button>
                      <button
                        type="button"
                        role="tab"
                        aria-selected={authMode === 'register'}
                        className={authMode === 'register' ? 'auth-tab active' : 'auth-tab'}
                        onClick={() => { setAuthMode('register'); clearFeedback() }}
                      >
                        Create account
                      </button>
                    </div>
                    <form className="stack-form" onSubmit={(event) => void submitAuth(event)}>
                      {authMode === 'register' && (
                        <>
                          <label>
                            Full name
                            <input name="name" autoComplete="name" required maxLength={120} />
                          </label>
                          <label>
                            I am joining as
                            <select
                              name="role"
                              value={registerRole}
                              onChange={(event) => setRegisterRole(event.currentTarget.value === 'RESTAURANT' ? 'RESTAURANT' : 'CUSTOMER')}
                            >
                              <option value="CUSTOMER">Customer</option>
                              <option value="RESTAURANT">Restaurant</option>
                            </select>
                          </label>
                          <label>
                            City
                            <input name="city" defaultValue="Pune" required maxLength={120} />
                          </label>
                          {registerRole === 'RESTAURANT' && (
                            <>
                              <label>
                                Restaurant name
                                <input name="restaurantName" maxLength={160} required />
                              </label>
                              <label>
                                Restaurant address
                                <input name="address" maxLength={500} />
                              </label>
                            </>
                          )}
                        </>
                      )}
                      <label>
                        Email
                        <input name="email" type="email" autoComplete="email" required maxLength={254} />
                      </label>
                      <label>
                        Password
                        <input
                          name="password"
                          type="password"
                          autoComplete={authMode === 'login' ? 'current-password' : 'new-password'}
                          minLength={8}
                          maxLength={72}
                          required
                        />
                      </label>
                      <button className="button button-green button-full" type="submit" disabled={submitting}>
                        {submitting ? 'Please wait...' : authMode === 'login' ? 'Sign in' : 'Create account'}
                      </button>
                    </form>
                  </div>
                )}
              </section>

              {session?.user.role === 'RESTAURANT' && (
                <section className="side-card offer-form-card">
                  <div className="side-card-heading">
                    <p className="eyebrow eyebrow-dark">FOR RESTAURANTS</p>
                    <h3>Share today's surplus.</h3>
                    <p className="form-intro">Create an offer and let your neighbourhood know.</p>
                  </div>
                  <form className="stack-form" onSubmit={(event) => void createOffer(event)}>
                    <label>
                      Meal title
                      <input name="title" value={offerForm.title} onChange={updateOfferForm} required maxLength={160} />
                    </label>
                    <label>
                      Description
                      <textarea name="description" value={offerForm.description} onChange={updateOfferForm} rows={2} maxLength={2000} />
                    </label>
                    <div className="form-two">
                      <label>
                        Original price
                        <input name="originalPrice" type="number" min="0.01" step="0.01" value={offerForm.originalPrice} onChange={updateOfferForm} required />
                      </label>
                      <label>
                        Rescue price
                        <input name="discountedPrice" type="number" min="0.01" step="0.01" value={offerForm.discountedPrice} onChange={updateOfferForm} required />
                      </label>
                    </div>
                    <div className="form-two">
                      <label>
                        Portions
                        <input name="quantityAvailable" type="number" min="1" step="1" value={offerForm.quantityAvailable} onChange={updateOfferForm} required />
                      </label>
                      <label>
                        City
                        <input name="city" value={offerForm.city} onChange={updateOfferForm} required maxLength={120} />
                      </label>
                    </div>
                    <div className="form-two">
                      <label>
                        Pickup starts
                        <input name="pickupStart" type="datetime-local" value={offerForm.pickupStart} onChange={updateOfferForm} required />
                      </label>
                      <label>
                        Pickup ends
                        <input name="pickupEnd" type="datetime-local" value={offerForm.pickupEnd} onChange={updateOfferForm} required />
                      </label>
                    </div>
                    <div className="form-two">
                      <label>
                        Latitude
                        <input name="latitude" type="number" min="-90" max="90" step="any" value={offerForm.latitude} onChange={updateOfferForm} required />
                      </label>
                      <label>
                        Longitude
                        <input name="longitude" type="number" min="-180" max="180" step="any" value={offerForm.longitude} onChange={updateOfferForm} required />
                      </label>
                    </div>
                    <button className="button button-green button-full" type="submit" disabled={submitting}>
                      {submitting ? 'Publishing...' : 'Publish offer'}
                    </button>
                  </form>
                </section>
              )}
            </aside>
          </div>
        </section>

        <section className="activity-section" id="activity">
          <div className="content-wrap">
            <div className="section-heading activity-heading">
              <div>
                <p className="eyebrow eyebrow-dark">THE GOOD YOU'RE DOING</p>
                <h2>{session?.user.role === 'RESTAURANT' ? 'Neighbourhood pickups' : 'Your rescued meals'}<span className="heading-period">.</span></h2>
                <p className="section-subtitle">
                  {session?.user.role === 'RESTAURANT'
                    ? 'Confirm a pickup when a customer arrives.'
                    : 'Your reservations and pickup details live here.'}
                </p>
              </div>
              {session && session.user.role !== 'ADMIN' && (
                <span className="activity-count">{reservations.length} {reservations.length === 1 ? 'reservation' : 'reservations'}</span>
              )}
            </div>

            {!session ? (
              <div className="activity-empty">Sign in to see your reservations and pickup details.</div>
            ) : session.user.role === 'ADMIN' ? (
              <div className="activity-empty">Switch to a customer or restaurant account to manage reservations.</div>
            ) : reservations.length === 0 ? (
              <div className="activity-empty">Nothing here yet. Your next good meal is waiting above.</div>
            ) : (
              <div className="reservation-list">
                {reservations.map((reservation) => (
                  <article className="reservation-row" key={reservation.id}>
                    <div className="reservation-symbol" aria-hidden="true">FR</div>
                    <div className="reservation-detail">
                      <h3>{reservation.offerTitle}</h3>
                      <p>
                        {session.user.role === 'RESTAURANT'
                          ? `Reserved by ${reservation.customerName}`
                          : reservation.restaurantName}
                        {' · '}{reservation.quantity} {reservation.quantity === 1 ? 'meal' : 'meals'}
                      </p>
                    </div>
                    <div className="reservation-code">
                      <span>{session.user.role === 'RESTAURANT' ? 'PICKUP CODE' : 'YOUR PICKUP CODE'}</span>
                      <strong>{reservation.pickupCode}</strong>
                    </div>
                    <span className={`status-pill status-${reservation.status.toLowerCase()}`}>{reservation.status.toLowerCase()}</span>
                    {session.user.role === 'RESTAURANT' && reservation.status === 'CONFIRMED' && (
                      <button className="button button-green button-small" onClick={() => void collectReservation(reservation)} disabled={submitting}>
                        Confirm pickup
                      </button>
                    )}
                    {session.user.role === 'CUSTOMER' && reservation.status === 'CONFIRMED' && (
                      <button className="button button-quiet" onClick={() => void cancelReservation(reservation)} disabled={submitting}>
                        Cancel
                      </button>
                    )}
                  </article>
                ))}
              </div>
            )}
          </div>
        </section>
      </main>

      <footer className="footer">
        <a className="brand brand-footer" href="#"><span className="brand-mark">F</span><span>food<span className="brand-light">rescue</span></span></a>
        <p>Good food deserves another chance.</p>
        <a href="#marketplace">Back to meals ↑</a>
      </footer>
    </div>
  )
}

export default App
