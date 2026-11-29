# D17 Banking System

Projet académique de simulation bancaire basé sur une architecture Microservices.

## Architecture

- Backend : Spring Boot, Java 21
- Base de données : PostgreSQL
- Backoffice : React et Vite
- Application mobile : Android Java
- Conteneurisation : Docker Compose
- Communication : REST API et WebSocket

## Microservices

| Service | Port |
|---|---|
| Customer Service | 8081 |
| Account Service | 8082 |
| Transaction Service | 8083 |
| Notification Service | 8084 |

## Fonctionnalités

- Gestion des clients
- Validation des inscriptions
- Gestion des comptes bancaires
- Virements, dépôts et retraits
- Historique des transactions
- Notifications en temps réel
- Notifications par e-mail
- Tableau de bord administratif
- Application mobile Android

## Structure du projet

- backend/ : Microservices Spring Boot
- backoffice/ : Interface administrative React
- android/ : Application mobile Android

## Installation

### Backend

Configurer backend/.env à partir de backend/.env.example.

    cd backend
    docker compose up --build -d

### Backoffice

    cd backoffice
    npm ci
    npm run dev

### Android

Ouvrir le dossier android avec Android Studio.

## Sécurité

Projet de démonstration académique utilisant des données fictives.
Ne pas utiliser en production.
L'authentification administrative est expérimentale.
Les fichiers contenant des secrets ne doivent pas être publiés.
