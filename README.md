# Titan Tunnel Pro

Application Android de tunneling, signée **Titan Security Admin**.

## Modes inclus
VLESS · VMess · Trojan · Shadowsocks · SOCKS5 · HTTP Proxy · SSH · WireGuard  
Transports : TCP, WebSocket, gRPC, HTTPUpgrade, XHTTP, HTTP/2 — Sécurité : TLS, REALITY  
Import par lien : `vless://` `vmess://` `trojan://` `ss://` `socks5://` `ssh://`

## Obtenir l'APK depuis ton téléphone (sans PC)
1. Sur GitHub, crée un dépôt **privé** et envoie tout le contenu de ce dossier.
2. Dépôt → Settings → Secrets and variables → Actions → New secret :
   `KEYSTORE_PASSWORD` = un mot de passe de ton choix.
3. Onglet Actions → « Build Titan Tunnel Pro » → Run workflow.
4. Télécharge l'artefact `TitanTunnelPro-APK`, décompresse, installe l'APK.
5. **Important :** télécharge aussi `SAUVEGARDE-CLE-titan`, ouvre `titan.jks.b64`, copie son
   texte dans un second secret `KEYSTORE_BASE64`. Ainsi toutes les futures versions
   garderont la même signature Titan Security Admin.

## Logo
Remplace `app/src/main/res/drawable/ic_titan_logo.xml` (ou ajoute ton image PNG dans
`res/mipmap-*` et adapte `ic_launcher.xml`).

## Notes
- Toute l'interface avec le moteur Xray est dans `XrayCore.kt`.
- SSH : mot de passe uniquement, DNS en TCP (UDP non relayé par SSH).
- Licence : respecte celle de libv2ray/Xray (MPL/GPL selon la version).
