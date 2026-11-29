import { Link, Route, Routes } from 'react-router-dom'
import { Gabarit, ReserveA } from './composants/Gabarit'
import { TitrePage } from './composants/commun'
import { Accueil } from './pages/Accueil'
import { Annonces } from './pages/Annonces'
import { ComptePersonnel } from './pages/ComptePersonnel'
import { Connexion } from './pages/Connexion'
import { Espaces } from './pages/Espaces'
import { FicheEspace } from './pages/FicheEspace'
import { FicheReservation } from './pages/FicheReservation'
import { MesReservations } from './pages/MesReservations'
import { Notifications } from './pages/Notifications'
import { FicheSignalement, Signalements } from './pages/Signalements'
import { AdminBlocages } from './pages/admin/AdminBlocages'
import { AdminCatalogue } from './pages/admin/AdminCatalogue'
import { AdminComptes } from './pages/admin/AdminComptes'
import { AdminEspaces } from './pages/admin/AdminEspaces'
import { AdminParametres } from './pages/admin/AdminParametres'
import { AdminReservations } from './pages/admin/AdminReservations'
import { AdminStatistiques } from './pages/admin/AdminStatistiques'

function Introuvable() {
  return (
    <>
      <TitrePage>Page introuvable</TitrePage>
      <p>
        <Link to="/">Retour à l'accueil</Link>
      </p>
    </>
  )
}

export function App() {
  return (
    <Routes>
      <Route path="/connexion" element={<Connexion />} />
      <Route element={<Gabarit />}>
        <Route index element={<Accueil />} />
        <Route path="espaces" element={<Espaces />} />
        <Route path="espaces/:id" element={<FicheEspace />} />
        <Route path="reservations" element={<MesReservations />} />
        <Route path="reservations/:id" element={<FicheReservation />} />
        <Route path="compte" element={<ComptePersonnel />} />
        <Route path="notifications" element={<Notifications />} />
        <Route path="signalements" element={<Signalements />} />
        <Route path="signalements/:id" element={<FicheSignalement />} />
        <Route path="annonces" element={<Annonces />} />
        <Route path="admin" element={<ReserveA role="ADMINISTRATEUR" />}>
          <Route path="espaces" element={<AdminEspaces />} />
          <Route path="catalogue" element={<AdminCatalogue />} />
          <Route path="comptes" element={<AdminComptes />} />
          <Route path="reservations" element={<AdminReservations />} />
          <Route path="blocages" element={<AdminBlocages />} />
          <Route path="tableau-de-bord" element={<AdminStatistiques />} />
          <Route path="annonces" element={<Annonces administration />} />
          <Route path="parametres" element={<AdminParametres />} />
        </Route>
        <Route path="*" element={<Introuvable />} />
      </Route>
    </Routes>
  )
}
