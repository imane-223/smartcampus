import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { App } from './App'
import { ADMIN, CATALOGUE, SALMA, SANS_SESSION, rendre, sessionDe, simulerApi } from './test/outils'

const accueil = {
  'GET /api/annonces': { corps: { content: [], page: 0, size: 3, totalElements: 0 } },
  'GET /api/statistiques': { corps: { enAttente: 0, prochaines: 0, signalementsOuverts: 0 } },
}
const vide = { corps: { content: [], page: 0, size: 5, totalElements: 0 } }

describe('navigation selon le rôle', () => {
  it('renvoie un visiteur anonyme vers la connexion', async () => {
    simulerApi(SANS_SESSION)
    rendre(<App />, '/reservations')

    expect(await screen.findByRole('heading', { level: 1, name: 'Connexion' })).toBeInTheDocument()
  })

  it('n’offre à l’étudiante aucun lien d’administration', async () => {
    simulerApi({ ...sessionDe(SALMA), ...accueil, 'GET /api/reservations/miennes': vide })
    rendre(<App />, '/')

    expect(await screen.findByRole('heading', { level: 1, name: 'Bonjour Salma Bennani' })).toBeInTheDocument()
    const navigation = screen.getByRole('navigation', { name: 'Navigation principale' })
    expect(within(navigation).getAllByRole('link').map((l) => l.textContent?.replace(/^./u, ''))).toEqual([
      'Accueil',
      'Espaces',
      'Mes réservations',
      'Signalements',
      'Annonces',
    ])
    expect(screen.getByRole('img', { name: 'ENSA Khouribga' })).toBeInTheDocument()
    expect(screen.getByRole('img', { name: 'Université Sultan Moulay Slimane' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Administration' })).not.toBeInTheDocument()
  })

  it('offre à l’administrateur la gestion des espaces, des réservations et des blocages', async () => {
    simulerApi({ ...sessionDe(ADMIN), ...accueil, 'GET /api/reservations/miennes': vide })
    rendre(<App />, '/')

    await screen.findByRole('heading', { level: 1, name: 'Bonjour Nadia Tazi' })
    const navigation = screen.getByRole('navigation', { name: 'Navigation principale' })
    expect(within(navigation).getAllByRole('link').map((l) => l.textContent?.replace(/^./u, ''))).toEqual([
      'Accueil',
      'Espaces',
      'Mes réservations',
      'Signalements',
      'Annonces',
      'Tableau de bord',
      'Gérer les espaces',
      'Catégories et bâtiments',
      'Toutes les réservations',
      'Blocages',
      'Comptes',
      'Gérer les annonces',
      'Paramètres',
    ])
    expect(screen.getByText('Administration')).toBeInTheDocument()
  })

  it('ramène à l’accueil une étudiante qui saisit une adresse d’administration', async () => {
    simulerApi({ ...sessionDe(SALMA), ...accueil, 'GET /api/reservations/miennes': vide })
    rendre(<App />, '/admin/blocages')

    expect(await screen.findByRole('heading', { level: 1, name: 'Bonjour Salma Bennani' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Blocages de maintenance' })).not.toBeInTheDocument()
  })

  it('affiche les heures du campus avec le décalage annoncé par le serveur', async () => {
    simulerApi({ ...sessionDe(SALMA), ...accueil, 'GET /api/reservations/miennes': vide })
    rendre(<App />, '/')

    expect(await screen.findByText(/en heure du campus\s*\(UTC\+01:00\)/)).toBeInTheDocument()
    expect(screen.getByText(/le lundi, mardi, mercredi, jeudi, vendredi, samedi/)).toBeInTheDocument()
  })

  it('place le focus sur le titre à chaque changement de page', async () => {
    simulerApi({
      ...sessionDe(SALMA), ...accueil,
      'GET /api/reservations/miennes': vide,
      ...CATALOGUE,
      'GET /api/espaces': vide,
    })
    const utilisateur = userEvent.setup()
    rendre(<App />, '/')
    await screen.findByRole('heading', { level: 1, name: 'Bonjour Salma Bennani' })

    await utilisateur.click(within(screen.getByRole('navigation', { name: 'Navigation principale' })).getByRole('link', { name: 'Espaces' }))

    const titre = await screen.findByRole('heading', { level: 1, name: 'Espaces' })
    expect(titre).toHaveFocus()
    expect(document.title).toBe('Espaces — SmartCampus')
  })

  it('se déconnecte et revient à la connexion', async () => {
    const simulation = simulerApi({
      ...sessionDe(SALMA), ...accueil,
      'GET /api/reservations/miennes': vide,
      'POST /api/auth/logout': { status: 204 },
    })
    const utilisateur = userEvent.setup()
    rendre(<App />, '/')

    await utilisateur.click(await screen.findByRole('button', { name: 'Se déconnecter' }))
    expect(simulation.vers('POST', '/api/auth/logout')).toHaveLength(0)
    await utilisateur.click(screen.getByRole('button', { name: 'Oui, me déconnecter' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Connexion' })).toBeInTheDocument()
    expect(simulation.vers('POST', '/api/auth/logout')).toHaveLength(1)
  })
})
