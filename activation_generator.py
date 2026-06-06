#!/usr/bin/env python3
import hashlib
import re
import sys

# Dictionnaire des clés de sel privées pour chaque application de la suite
# Ces clés doivent correspondre STRICTEMENT à celles configurées dans le code de chaque application
SALTS = {
    "1": ("Gestion de Stock", "IntriMind_Secret_Salt_Boulangerie_Stock_2026!"),
    "2": ("Vente", "IntriMind_Secret_Salt_Boulangerie_Ventes_2026!"),
    "3": ("Salaire", "IntriMind_Secret_Salt_Boulangerie_Salaries_2026!"),
    "4": ("Master Suite (Toutes)", "IntriMind_Secret_Salt_Boulangerie_Suite_2026!")
}


def generate_license_key(device_id: str, salt: str) -> str:
    """Calcule une clé de licence unique basée sur la signature de l'appareil et le sel privé."""
    device_id = device_id.strip().upper()

    # Création du hachage SHA-256 (ID Appareil + Sel Secret)
    hasher = hashlib.sha256()
    hasher.update((device_id + salt).encode("utf-8"))
    raw_hash = hasher.hexdigest().upper()

    # Extraction des 16 premiers caractères pour former : LIC-XXXX-XXXX-XXXX-XXXX
    part = raw_hash[:16]
    key = f"LIC-{part[0:4]}-{part[4:8]}-{part[8:12]}-{part[12:16]}"
    return key


def print_banner():
    print("=" * 60)
    print("         INTRIMIND - BANQUE DE LICENCES & ACTIVATION         ")
    print("               Suite Boulangerie (Vente & Salaire)           ")
    print("=" * 60)


def main():
    print_banner()

    # Étape 1 : Sélectionner l'application
    print("Choisissez l'application à activer :")
    for key, (app_name, _) in SALTS.items():
        print(f"  [{key}] {app_name}")
    
    try:
        choice = input("Votre choix (1-4) [Par défaut: 1] : ").strip()
    except (KeyboardInterrupt, EOFError):
        print("\nAnnulé.")
        sys.exit(0)
        
    if not choice:
        choice = "1"
        
    if choice not in SALTS:
        print("\nErreur : Choix invalide !")
        sys.exit(1)
        
    app_name, salt = SALTS[choice]
    print(f"\n-> Sélectionné : {app_name}")

    # Étape 2 : Entrer l'ID de l'appareil du client
    if len(sys.argv) > 1:
        dev_id = sys.argv[1].strip()
    else:
        print("\nSaisissez l'ID de l'appareil du client (ex: IM-ABCD-EFGH-IJKL) :")
        try:
            dev_id = input(" >> ").strip()
        except (KeyboardInterrupt, EOFError):
            print("\nAnnulé.")
            sys.exit(0)

    if not dev_id:
        print("\nErreur : ID de l'appareil vide !")
        sys.exit(1)

    # Nettoyage et formatage
    dev_id_clean = dev_id.upper().replace(" ", "")

    # Vérification rapide du format attendu : IM-XXXX-XXXX-XXXX
    pattern = r"IM-[A-F0-9]{4}-[A-F0-9]{4}-[A-F0-9]{4}"
    if not re.match(pattern, dev_id_clean):
        print(f"\n[⚠️  Attention] L'ID saisi '{dev_id}' ne semble pas suivre le format standard (IM-XXXX-XXXX-XXXX).")
        confirm = input("Voulez-vous quand même continuer ? (O/N) : ").strip().upper()
        if confirm != "O":
            print("Annulé.")
            sys.exit(0)

    # Génération de la clé correspondante
    license_key = generate_license_key(dev_id_clean, salt)

    # Affichage du résultat final
    print("\n" + "-" * 60)
    print(f" Application : {app_name}")
    print(f" ID Client   : {dev_id_clean}")
    print(f" Clé Unique  : {license_key}")
    print("-" * 60)
    print("\nCopiez la clé de licence ci-dessus et envoyez-la à votre client.")
    print("Elle lui servira à débloquer définitivement son application.\n")


if __name__ == "__main__":
    main()
