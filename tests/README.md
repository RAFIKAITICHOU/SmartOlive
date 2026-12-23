# Suite de Tests — Olive Disease Platform (OLV-2)

Ce dossier regroupe les outils de validation automatisée du Sprint 4 :

| Dossier / Fichier | Outil | Objectif |
| :--- | :--- | :--- |
| `postman/olive-disease-platform.postman_collection.json` | Postman / Newman | Scénarios API REST complets (`R01`–`R06`) via l'API Gateway |
| `e2e/run_e2e_smoke_and_security.sh` | Bash / `curl` / Python | Test End-to-End automatisé réel sur la stack Docker (Auth, RBAC, qualité image, MinIO, RabbitMQ, gRPC IA, validation agronome, alertes, notifications) |
| `performance/olive-platform-load-test.jmx` | Apache JMeter | Plan de charge 20 utilisateurs simultanés (`ENF06`, latence p50/p95/p99, débit, taux d'erreur) |
| `security/run_security_audit.sh` | Bash / Trivy | Audit sécurité : absence de secrets committés, conteneurs non-root, scan vulnérabilités Trivy |

## Commandes rapides

```bash
# 1. Exécuter le test End-to-End complet sur la stack Docker locale
bash tests/e2e/run_e2e_smoke_and_security.sh http://localhost:8080

# 2. Exécuter l'audit sécurité
bash tests/security/run_security_audit.sh

# 3. Lancer le plan de charge JMeter (en mode CLI non-GUI)
jmeter -n -t tests/performance/olive-platform-load-test.jmx -l tests/performance/results.jtl -e -o tests/performance/report
```
