# Contrat REST proposé

## Customer Service — 8081
- POST /api/customers : firstName, lastName, email, cni (8 digits, 0/1 prefix), phone
- GET /api/customers
- GET /api/customers/{id}
- PUT /api/customers/{id}
- DELETE /api/customers/{id}

## Account Service — 8082
- POST /api/accounts : customerId, accountNumber (fictif), balance, cardLast4, transactionPin
- GET /api/accounts/customer/{customerId}
- GET /api/accounts/{id}
- PATCH /api/accounts/{id}/status?status=BLOCKED
Ne jamais accepter ni retourner un numéro de carte complet ou un CVV.

## Transaction Service — 8083
- POST /api/transactions/transfer : sourceAccountId, destinationAccountId, amount, transactionPin
- GET /api/transactions/account/{accountId}
Le parcours utilisateur : saisir montant et bénéficiaire, appuyer sur OK, saisir le PIN à 4 chiffres, puis confirmer. Le backend vérifie le PIN et exécute le transfert. Après réussite, le Notification Service envoie un e-mail avec les détails et le nouveau solde.
Refuser montant <= 0, compte bloqué, solde insuffisant ou PIN invalide.
Utiliser BigDecimal. Le flux multi-bases doit prévoir compensation / Saga.

## Notification Service — 8084
- POST /api/notifications
- GET /api/notifications/customer/{customerId}
Chaque notification enregistre le type, message, date et statut PENDING/SENT/FAILED.
Le contenu d'un e-mail de transaction doit inclure montant, date, référence et résultat,
sans jamais inclure PIN, OTP ou données complètes de carte.

## Validation
- CNI : ^[01][0-9]{7}$
- Nom/prénom : lettres Unicode, espaces, apostrophe ou tiret entre les mots.
- Email : validation syntaxique standard avec domaine et extension.
- PIN : ^[0-9]{4}$
- cardLast4 : ^[0-9]{4}$
