import { describe, expect, it, vi } from 'vitest'
import { erreurApi, simulerApi } from '../test/outils'
import { ErreurApi, api, surSessionPerdue } from './client'

describe('client API', () => {
  it('demande un jeton CSRF puis le renvoie en en-tête pour une requête modifiante', async () => {
    const simulation = simulerApi({ 'POST /api/reservations': { status: 201, corps: { id: 1 } } })

    await api.post('/api/reservations', { espaceId: 1 })

    expect(simulation.appels.map((a) => `${a.methode} ${a.chemin}`)).toEqual([
      'GET /api/auth/csrf',
      'POST /api/reservations',
    ])
    expect(simulation.vers('POST', '/api/reservations')[0]?.enTetes['X-XSRF-TOKEN']).toBe('jeton-de-test')
  })

  it('relit le cookie à chaque requête : le jeton renouvelé par le serveur est pris en compte', async () => {
    const simulation = simulerApi({ 'POST /api/x': { status: 204 } })
    document.cookie = 'XSRF-TOKEN=premier; path=/'
    await api.post('/api/x')
    document.cookie = 'XSRF-TOKEN=second; path=/'
    await api.post('/api/x')

    expect(simulation.vers('POST', '/api/x').map((a) => a.enTetes['X-XSRF-TOKEN'])).toEqual(['premier', 'second'])
    expect(simulation.vers('GET', '/api/auth/csrf')).toHaveLength(0)
  })

  it("n'envoie pas de jeton CSRF pour une lecture", async () => {
    const simulation = simulerApi({ 'GET /api/espaces': { corps: { content: [] } } })

    await api.get('/api/espaces', { type: 'AMPHI', q: '', capaciteMin: undefined })

    const appel = simulation.vers('GET', '/api/espaces')[0]!
    expect(appel.enTetes['X-XSRF-TOKEN']).toBeUndefined()
    // Les filtres vides ne partent pas.
    expect(appel.recherche.toString()).toBe('type=AMPHI')
  })

  it('traduit une réponse d’erreur au format commun, champs et retryAt compris', async () => {
    simulerApi({
      'POST /api/auth/login': erreurApi(423, 'COMPTE_VERROUILLE', 'Réessayez dans 10 minutes.', {
        retryAt: '2026-11-16T09:15:00Z',
        fieldErrors: [{ field: 'courriel', message: 'Le courriel est obligatoire.' }],
      }),
    })

    const erreur = await api.post('/api/auth/login', {}).catch((e: unknown) => e)

    expect(erreur).toBeInstanceOf(ErreurApi)
    const e = erreur as ErreurApi
    expect(e.status).toBe(423)
    expect(e.code).toBe('COMPTE_VERROUILLE')
    expect(e.message).toBe('Réessayez dans 10 minutes.')
    expect(e.retryAt).toBe('2026-11-16T09:15:00Z')
    expect(e.champ('courriel')).toBe('Le courriel est obligatoire.')
    expect(e.champ('motDePasse')).toBeUndefined()
  })

  it('redemande un jeton et rejoue une fois quand le jeton CSRF est refusé', async () => {
    let tentatives = 0
    const simulation = simulerApi({
      'POST /api/x': () =>
        ++tentatives === 1 ? erreurApi(403, 'JETON_CSRF_INVALIDE', 'Jeton absent ou expiré.') : { status: 204 },
    })
    document.cookie = 'XSRF-TOKEN=perime; path=/'

    await api.post('/api/x')

    expect(simulation.vers('POST', '/api/x').map((a) => a.enTetes['X-XSRF-TOKEN'])).toEqual(['perime', 'jeton-de-test'])
  })

  it('signale la perte de session sur un 401, mais pas sur des identifiants refusés', async () => {
    simulerApi({
      'GET /api/espaces': erreurApi(401, 'NON_AUTHENTIFIE', 'Authentification requise.'),
      'POST /api/auth/login': erreurApi(401, 'IDENTIFIANTS_INVALIDES', 'Courriel ou mot de passe incorrect.'),
    })
    const ecouteur = vi.fn()
    const desabonner = surSessionPerdue(ecouteur)

    await api.post('/api/auth/login', {}).catch(() => undefined)
    expect(ecouteur).not.toHaveBeenCalled()
    await api.get('/api/espaces').catch(() => undefined)
    expect(ecouteur).toHaveBeenCalledTimes(1)
    desabonner()
  })

  it('transforme une panne réseau en message lisible', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    const erreur = (await api.get('/api/espaces').catch((e: unknown) => e)) as ErreurApi

    expect(erreur.code).toBe('RESEAU')
    expect(erreur.message).toMatch(/injoignable/)
  })
})
