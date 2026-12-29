# ---------- Étape 1 : compilation de l'interface ----------
FROM node:22-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build

# ---------- Étape 2 : Nginx sert l'interface et relaie /api ----------
FROM nginx:stable-alpine
# L'image officielle remplace ${API_UPSTREAM} au démarrage du conteneur.
ENV API_UPSTREAM=api:8081
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
