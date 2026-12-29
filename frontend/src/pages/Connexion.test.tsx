import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import { REGLES, SALMA, SANS_SESSION, erreurApi, rendre, simulerApi } from '../test/outils'
import { Connexion } from './Connexion'

function page() {
  return rendre(
    <Routes>
      <Route path="/connexion" element={<Connexion />} />
      <Route path="/" element={<h1>Accueil atteint</h1>} />
    </Routes>,
    '/connexion',
  )
}

describe('page de connexion', () => {
  it('associe une étiquette à chaque champ', async () => {
    simulerApi(SANS_SESSION)
    page()

    expect(await screen.findByRole('heading', { level: 1, name: 'Connexion' })).toBeInTheDocument()
    expect(screen.getByLabelText('Courriel')).toHaveAttribute('type', 'email')
    expect(screen.getByLabelText('Mot de passe')).toHaveAttribute('type', 'password')
    expect(screen.getByLabelText('Courriel')).toHaveAttribute('autocomplete', 'username')
    expect(screen.getByLabelText('Mot de passe')).toHaveAttribute('autocomplete', 'current-password')
  })

  it('se soumet à la touche Entrée depuis le champ mot de passe, et ouvre la session', async () => {
    const simulation = simulerApi({
      ...SANS_SESSION,
      'POST /api/auth/login': { corps: SALMA },
      'GET /api/reservations/regles': { corps: REGLES },
    })
    const utilisateur = userEvent.setup()
    page()

    await utilisateur.type(await screen.findByLabelText('Courriel'), 'salma.bennani@usms.ac.ma')
    await utilisateur.type(screen.getByLabelText('Mot de passe'), 'Etudiant-Demo-2026{Enter}')

    expect(await screen.findByRole('heading', { name: 'Accueil atteint' })).toBeInTheDocument()
    expect(simulation.vers('POST', '/api/auth/login')[0]?.corps).toEqual({
      courriel: 'salma.bennani@usms.ac.ma',
      motDePasse: 'Etudiant-Demo-2026',
    })
  })

  it('annonce le refus aux lecteurs d’écran, avec le message du serveur tel quel', async () => {
    simulerApi({
      ...SANS_SESSION,
      'POST /api/auth/login': erreurApi(401, 'IDENTIFIANTS_INVALIDES', 'Courriel ou mot de passe incorrect.'),
    })
    const utilisateur = userEvent.setup()
    page()

    await utilisateur.type(await screen.findByLabelText('Courriel'), 'inconnu@usms.ac.ma')
    await utilisateur.type(screen.getByLabelText('Mot de passe'), 'faux')
    await utilisateur.click(screen.getByRole('button', { name: 'Se connecter' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Courriel ou mot de passe incorrect.')
    // On reste sur la page, et le bouton redevient utilisable.
    expect(screen.getByRole('button', { name: 'Se connecter' })).toBeEnabled()
    expect(screen.queryByRole('heading', { name: 'Accueil atteint' })).not.toBeInTheDocument()
  })

  it('affiche le verrouillage avec sa durée relative, sans y ajouter d’heure', async () => {
    simulerApi({
      ...SANS_SESSION,
      'POST /api/auth/login': erreurApi(423, 'COMPTE_VERROUILLE', 'Compte temporairement verrouillé. Réessayez dans 10 minutes.', {
        retryAt: '2026-11-16T09:15:00Z',
      }),
    })
    const utilisateur = userEvent.setup()
    page()

    await utilisateur.type(await screen.findByLabelText('Courriel'), 'salma.bennani@usms.ac.ma')
    await utilisateur.type(screen.getByLabelText('Mot de passe'), 'Etudiant-Demo-2026{Enter}')

    const alerte = await screen.findByRole('alert')
    expect(alerte).toHaveTextContent('Réessayez dans 10 minutes.')
    expect(alerte.textContent).not.toMatch(/\d{1,2}\s?[:h]\s?\d{2}/)
  })

  it('relie l’erreur d’un champ à ce champ', async () => {
    simulerApi({
      ...SANS_SESSION,
      'POST /api/auth/login': erreurApi(400, 'VALIDATION', 'Certains champs sont invalides.', {
        fieldErrors: [{ field: 'motDePasse', message: 'Le mot de passe est obligatoire.' }],
      }),
    })
    const utilisateur = userEvent.setup()
    page()

    await utilisateur.type(await screen.findByLabelText('Courriel'), 'salma.bennani@usms.ac.ma{Enter}')

    const champ = screen.getByLabelText('Mot de passe')
    await waitFor(() => expect(champ).toHaveAttribute('aria-invalid', 'true'))
    expect(champ).toHaveAccessibleDescription('Le mot de passe est obligatoire.')
  })

  it('renvoie vers l’accueil un utilisateur déjà connecté', async () => {
    simulerApi({ 'GET /api/auth/me': { corps: SALMA }, 'GET /api/reservations/regles': { corps: REGLES } })
    page()

    expect(await screen.findByRole('heading', { name: 'Accueil atteint' })).toBeInTheDocument()
  })
})
