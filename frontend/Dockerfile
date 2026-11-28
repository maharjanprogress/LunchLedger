# ---- build ----
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npx ng build --configuration production

# ---- serve ----
FROM nginx:1.27-alpine
# nginx's entrypoint renders /etc/nginx/templates/*.template with env vars (BACKEND_URL).
ENV NGINX_ENVSUBST_FILTER=BACKEND_URL
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist/lunchledger/browser /usr/share/nginx/html
EXPOSE 80
