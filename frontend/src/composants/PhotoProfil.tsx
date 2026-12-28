import { useEffect, useState, type ChangeEvent } from 'react'

// Photo gardée dans ce navigateur seulement : le serveur ne la stocke pas.
const cle = (id: number) => `smartcampus-photo-${id}`
const SIGNAL = 'photo-profil'

function lire(id: number) {
  try { return localStorage.getItem(cle(id)) } catch { return null }
}

function usePhoto(id: number) {
  const [photo, setPhoto] = useState(() => lire(id))
  useEffect(() => {
    const relire = () => setPhoto(lire(id))
    relire()
    window.addEventListener(SIGNAL, relire)
    return () => window.removeEventListener(SIGNAL, relire)
  }, [id])
  return photo
}

export function Avatar({ id, initiales }: { id: number; initiales: string }) {
  const photo = usePhoto(id)
  return (
    <span aria-hidden="true" className="avatar">
      {photo ? <img src={photo} alt="" /> : initiales}
    </span>
  )
}

export function ChoixPhoto({ id, initiales }: { id: number; initiales: string }) {
  const photo = usePhoto(id)
  const [erreur, setErreur] = useState('')

  async function choisir(e: ChangeEvent<HTMLInputElement>) {
    const champ = e.target
    const fichier = champ.files?.[0]
    if (!fichier) return
    setErreur('')
    try {
      const image = await createImageBitmap(fichier)
      const cote = Math.min(image.width, image.height)
      const toile = document.createElement('canvas')
      toile.width = toile.height = 256
      toile.getContext('2d')!.drawImage(image, (image.width - cote) / 2, (image.height - cote) / 2, cote, cote, 0, 0, 256, 256)
      localStorage.setItem(cle(id), toile.toDataURL('image/jpeg', 0.85))
      window.dispatchEvent(new Event(SIGNAL))
    } catch {
      setErreur('Cette image n’a pas pu être enregistrée. Essayez un fichier JPG ou PNG.')
    }
    champ.value = ''
  }

  function retirer() {
    try { localStorage.removeItem(cle(id)) } catch { setErreur('Impossible de retirer la photo.') }
    window.dispatchEvent(new Event(SIGNAL))
  }

  return (
    <section className="carte formulaire-etroit bloc photo-profil" aria-labelledby="titre-photo">
      <h2 id="titre-photo">Photo de profil</h2>
      <Avatar id={id} initiales={initiales} />
      <label className="bouton secondaire">
        {photo ? 'Changer la photo' : 'Ajouter une photo'}
        <input type="file" accept="image/*" className="sr-seulement" onChange={(e) => void choisir(e)} />
      </label>
      {photo && <button type="button" className="bouton secondaire" onClick={retirer}>Retirer</button>}
      <p>La photo reste dans ce navigateur. Elle n’apparaît pas sur un autre appareil.</p>
      {erreur && <p role="alert">{erreur}</p>}
    </section>
  )
}
