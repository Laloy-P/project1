# Built from the repository root (see compose.yaml): the roadmap page bundles ../ROADMAP.md.
FROM node:24-alpine AS build
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY ROADMAP.md /app/
COPY frontend/ ./
RUN npx ng build

FROM nginx:1.29-alpine
COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/frontend/dist/frontend/browser /usr/share/nginx/html
EXPOSE 80
