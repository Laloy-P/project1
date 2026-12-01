#!/usr/bin/env python3
"""Generates the sample documents in this directory.

Every value is synthetic: identifiers are built here so that they pass their
checks (IBAN mod-97, NIR key, Luhn) but belong to no one. Names and addresses
are invented, emails use the exemple.fr domain and phone numbers come from the
ranges ARCEP reserves for fiction (01 99 00 .., 06 39 98 ..).

Standard library only, so it runs anywhere Python 3 does:

    python3 samples/generate.py

The output is deterministic: running it again rewrites identical files.
"""

from pathlib import Path

HERE = Path(__file__).resolve().parent

# --------------------------------------------------------------------------
# Synthetic identifiers
# --------------------------------------------------------------------------


def _mod97(digits: str) -> int:
    return int(digits) % 97


def _letters_to_digits(value: str) -> str:
    return "".join(str(int(c, 36)) for c in value)


def iban_fr(bank: str, branch: str, account: str) -> str:
    """A French IBAN passing mod-97, with a correct RIB key."""
    rib_key = 97 - (89 * int(bank) + 15 * int(branch) + 3 * int(account)) % 97
    bban = f"{bank}{branch}{account}{rib_key:02d}"
    check = 98 - _mod97(_letters_to_digits(bban + "FR00"))
    return f"FR{check:02d}{bban}"


def iban_passes(iban: str) -> bool:
    return _mod97(_letters_to_digits(iban[4:] + iban[:4])) == 1


def mistyped(iban: str) -> str:
    """The same IBAN with wrong check digits, as if typed by hand."""
    wrong = (int(iban[2:4]) + 3) % 100
    result = f"{iban[:2]}{wrong:02d}{iban[4:]}"
    assert not iban_passes(result)
    return result


def nir(sex: str, year: str, month: str, department: str, commune: str, order: str) -> str:
    """A NIR with its key; Corsican departments 2A and 2B count as 19 and 18."""
    body = sex + year + month + department + commune + order
    numeric = body.replace("2A", "19").replace("2B", "18")
    key = 97 - int(numeric) % 97
    return f"{body}{key:02d}"


def luhn_complete(partial: str) -> str:
    """Appends the digit that makes the whole number pass the Luhn check."""
    for digit in "0123456789":
        if luhn_passes(partial + digit):
            return partial + digit
    raise AssertionError("unreachable")


def luhn_passes(number: str) -> bool:
    total = 0
    for i, c in enumerate(reversed(number)):
        d = int(c)
        if i % 2 == 1:
            d *= 2
            if d > 9:
                d -= 9
        total += d
    return total % 10 == 0


def siret(siren_prefix: str, nic_prefix: str) -> str:
    """A SIRET whose SIREN and whole number both pass Luhn."""
    siren = luhn_complete(siren_prefix)
    return luhn_complete(siren + nic_prefix)


def grouped(value: str, sizes: list[int]) -> str:
    parts, i = [], 0
    for size in sizes:
        parts.append(value[i:i + size])
        i += size
    return " ".join(parts)


def in_fours(value: str) -> str:
    return " ".join(value[i:i + 4] for i in range(0, len(value), 4))


# --------------------------------------------------------------------------
# Minimal PDF writer (text, rectangles, lines; Helvetica in WinAnsiEncoding)
# --------------------------------------------------------------------------

A4 = (595, 842)

# Helvetica advance widths (1/1000 em) for the characters used in right-aligned figures.
_WIDTHS = {**{d: 556 for d in "0123456789"}, ",": 278, ".": 278, " ": 278, "-": 333, "%": 889, "€": 556}


def _escape(text: str) -> str:
    raw = text.encode("cp1252")
    out = []
    for byte in raw:
        ch = chr(byte)
        if ch in "()\\":
            out.append("\\" + ch)
        elif byte < 32 or byte > 126:
            out.append(f"\\{byte:03o}")
        else:
            out.append(ch)
    return "".join(out)


class Page:
    def __init__(self):
        self.ops: list[str] = []

    def text(self, x, y, value, size=10, bold=False):
        font = "F2" if bold else "F1"
        self.ops.append(f"BT /{font} {size} Tf {x:.2f} {y:.2f} Td ({_escape(value)}) Tj ET")

    def text_right(self, right, y, value, size=10, bold=False):
        width = sum(_WIDTHS.get(c, 556) for c in value) * size / 1000
        self.text(right - width, y, value, size, bold)

    def rect(self, x, y, w, h, gray=None, stroke=False):
        if gray is not None:
            self.ops.append(f"{gray} g {x} {y} {w} {h} re f 0 g")
        if stroke:
            self.ops.append(f"0.5 w {x} {y} {w} {h} re S")

    def line(self, x1, y1, x2, y2):
        self.ops.append(f"0.5 w {x1} {y1} m {x2} {y2} l S")

    def paragraph(self, x, y, lines, size=10, leading=14):
        """Writes lines downwards from y; returns the y below the last one."""
        for value in lines:
            self.text(x, y, value, size)
            y -= leading
        return y


def write_pdf(path: Path, pages: list[Page], title: str):
    objects: list[bytes] = []

    def add(body: bytes) -> int:
        objects.append(body)
        return len(objects)

    catalog = add(b"")  # filled in below
    pages_id = add(b"")
    font1 = add(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>")
    font2 = add(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>")
    info = add(f"<< /Title ({_escape(title)}) /Producer (samples/generate.py) >>".encode("latin-1"))
    page_ids = []
    for page in pages:
        stream = "\n".join(page.ops).encode("latin-1")
        content = add(b"<< /Length %d >>\nstream\n" % len(stream) + stream + b"\nendstream")
        page_ids.append(add(
            f"<< /Type /Page /Parent {pages_id} 0 R /MediaBox [0 0 {A4[0]} {A4[1]}] "
            f"/Resources << /Font << /F1 {font1} 0 R /F2 {font2} 0 R >> >> /Contents {content} 0 R >>".encode()))
    objects[catalog - 1] = f"<< /Type /Catalog /Pages {pages_id} 0 R >>".encode()
    kids = " ".join(f"{i} 0 R" for i in page_ids)
    objects[pages_id - 1] = f"<< /Type /Pages /Kids [{kids}] /Count {len(page_ids)} >>".encode()

    out = bytearray(b"%PDF-1.4\n%\xe2\xe3\xcf\xd3\n")
    offsets = []
    for number, body in enumerate(objects, start=1):
        offsets.append(len(out))
        out += f"{number} 0 obj\n".encode() + body + b"\nendobj\n"
    xref = len(out)
    out += f"xref\n0 {len(objects) + 1}\n0000000000 65535 f \n".encode()
    for offset in offsets:
        out += f"{offset:010d} 00000 n \n".encode()
    out += (f"trailer\n<< /Size {len(objects) + 1} /Root {catalog} 0 R /Info {info} 0 R >>\n"
            f"startxref\n{xref}\n%%EOF\n").encode()
    path.write_bytes(bytes(out))


# --------------------------------------------------------------------------
# The fictional cast
# --------------------------------------------------------------------------

EMPLOYER = {
    "name": "ATELIERS NUMÉRIQUES DU LAC",
    "street": "8 quai des Tisserands",
    "city": "69002 Lyon",
    "siret": siret("81245367", "0004"),
    "naf": "6201Z",
    "email": "paie@exemple.fr",
    "phone": "01 99 00 27 45",
}

EMPLOYEE = {
    "name": "Camille ROUSSEL",
    "street": "14 rue des Glycines",
    "city": "69007 Lyon",
    "nir": nir("2", "91", "04", "69", "383", "127"),
    "email": "camille.roussel@exemple.fr",
    "phone": "06 39 98 41 27",
    "iban": iban_fr("30004", "01847", "00012345678"),
}

NEW_HIRE = {
    "name": "Lucas FERRANDI",
    "street": "3 montée Saint-Barthélemy",
    "city": "69005 Lyon",
    "birth": "12 juin 1993 à Ajaccio (2A)",
    "nir": nir("1", "93", "06", "2A", "004", "058"),
    "email": "lucas.ferrandi@exemple.fr",
    "phone": "+33 6 39 98 63 10",
    "iban": iban_fr("20041", "01005", "05001234567"),
    "card": luhn_complete("497010" + "123456789"),
}

BANK = {
    "name": "BANQUE FICTIVE DU RHÔNE",
    "branch": "Agence Lyon Bellecour",
    "street": "21 place Bellecour",
    "city": "69002 Lyon",
    "phone": "01 99 00 63 81",
    "bic": "BFRHFRPPXXX",
}

RIB_HOLDER = {
    "name": "M. Antoine DELAUNAY",
    "street": "27 avenue des Platanes",
    "city": "69100 Villeurbanne",
    "bank": "30002", "branch": "00550", "account": "00001578419",
}


# --------------------------------------------------------------------------
# Documents
# --------------------------------------------------------------------------


def payslip() -> list[Page]:
    p = Page()
    w, top = A4[0], A4[1]
    p.text(40, top - 50, "BULLETIN DE PAIE", 18, bold=True)
    p.text(40, top - 68, "Période du 01/10/2026 au 31/10/2026   ·   Paiement le 30/10/2026", 9)

    # Employer block
    p.rect(40, top - 175, 250, 90, stroke=True)
    p.text(50, top - 102, EMPLOYER["name"], 10, bold=True)
    p.paragraph(50, top - 117, [
        EMPLOYER["street"],
        EMPLOYER["city"],
        f"SIRET : {grouped(EMPLOYER['siret'], [3, 3, 3, 5])}",
        f"Code NAF : {EMPLOYER['naf']}",
        f"Service paie : {EMPLOYER['email']}",
    ], size=9, leading=12)

    # Employee block
    p.rect(305, top - 175, 250, 90, stroke=True)
    p.text(315, top - 102, EMPLOYEE["name"], 10, bold=True)
    p.paragraph(315, top - 117, [
        EMPLOYEE["street"],
        EMPLOYEE["city"],
        f"N° de sécurité sociale : {grouped(EMPLOYEE['nir'], [1, 2, 2, 2, 3, 3, 2])}",
        "Emploi : Développeuse senior   ·   Statut : cadre",
        "Entrée le 02/05/2022   ·   Matricule : A-0417",
    ], size=9, leading=12)

    # Pay lines
    y = top - 205
    p.rect(40, y - 4, w - 80, 18, gray=0.88)
    p.text(46, y + 1, "Rubrique", 9, bold=True)
    p.text_right(340, y + 1, "Base", 9, bold=True)
    p.text_right(420, y + 1, "Taux", 9, bold=True)
    p.text_right(549, y + 1, "Montant", 9, bold=True)
    rows = [
        ("Salaire de base", "151,67", "26,3700", "3 999,54"),
        ("Prime d'ancienneté", "", "", "120,00"),
        ("Salaire brut", "", "", "4 119,54"),
        ("Santé - complémentaire", "4 119,54", "1,2500", "-51,49"),
        ("Retraite complémentaire T1", "3 925,00", "4,0100", "-157,39"),
        ("Assurance chômage", "4 119,54", "0,0000", "0,00"),
        ("CSG déductible", "4 048,20", "6,8000", "-275,28"),
        ("CSG/CRDS non déductible", "4 048,20", "2,9000", "-117,40"),
        ("Titres-restaurant (part salariale)", "20", "4,5000", "-90,00"),
    ]
    y -= 20
    for label, base, rate, amount in rows:
        bold = label == "Salaire brut"
        p.text(46, y, label, 9, bold=bold)
        p.text_right(340, y, base, 9)
        p.text_right(420, y, rate, 9)
        p.text_right(549, y, amount, 9, bold=bold)
        p.line(40, y - 5, w - 40, y - 5)
        y -= 18

    y -= 10
    p.rect(330, y - 8, 225, 24, gray=0.88)
    p.text(340, y, "NET À PAYER", 11, bold=True)
    p.text_right(549, y, "3 427,98 €", 11, bold=True)

    y -= 45
    p.text(40, y, "Paiement par virement", 10, bold=True)
    p.paragraph(40, y - 16, [
        f"Titulaire : {EMPLOYEE['name']}",
        f"IBAN : {in_fours(EMPLOYEE['iban'])}",
        "Net imposable : 3 783,44 €   ·   Prélèvement à la source (taux 7,9 %) : -298,89 €",
    ], size=9, leading=13)

    y -= 80
    p.text(40, y, "Une question sur votre bulletin ?", 10, bold=True)
    p.paragraph(40, y - 16, [
        f"Écrivez à {EMPLOYER['email']} ou appelez le {EMPLOYER['phone']} (du lundi au vendredi, 9 h - 17 h).",
        f"Coordonnées de la salariée connues du service : {EMPLOYEE['email']}, {EMPLOYEE['phone']}.",
    ], size=9, leading=13)

    p.text(40, 40, "Document fictif généré pour la démonstration : aucune donnée réelle.", 8)
    p.text(40, 28, "Conservez ce bulletin de paie sans limitation de durée.", 8)
    return [p]


def rib() -> list[Page]:
    p = Page()
    w, top = A4[0], A4[1]
    holder = RIB_HOLDER
    iban = iban_fr(holder["bank"], holder["branch"], holder["account"])
    account = holder["account"]
    rib_key = iban[-2:]

    p.text(40, top - 50, BANK["name"], 16, bold=True)
    p.paragraph(40, top - 68, [BANK["branch"], f"{BANK['street']}, {BANK['city']}",
                               f"Tél. agence : {BANK['phone']}"], size=9, leading=12)

    p.rect(40, top - 140, w - 80, 26, gray=0.88)
    p.text(50, top - 131, "RELEVÉ D'IDENTITÉ BANCAIRE", 13, bold=True)

    y = top - 170
    p.text(40, y, "Titulaire du compte", 10, bold=True)
    p.paragraph(40, y - 16, [holder["name"], holder["street"], holder["city"]], size=10, leading=14)

    y -= 80
    p.rect(40, y - 112, w - 80, 128, stroke=True)
    p.text(50, y, "Identifiant national (RIB)", 10, bold=True)
    p.paragraph(50, y - 18, [
        f"Code banque : {holder['bank']}",
        f"Code guichet : {holder['branch']}",
        f"Numéro de compte : {account}",
        f"Clé RIB : {rib_key}",
    ], size=10, leading=15)
    p.text(300, y, "Identifiant international", 10, bold=True)
    p.paragraph(300, y - 18, ["IBAN", in_fours(iban), "", f"BIC : {BANK['bic']}"], size=10, leading=15)

    y -= 150
    p.text(40, y, "Pour le prélèvement ou le virement de vos revenus", 10, bold=True)
    p.paragraph(40, y - 16, [
        "Remettez ce relevé à votre employeur, à votre caisse de retraite ou à tout organisme qui",
        "doit vous verser de l'argent ou prélever des sommes sur votre compte.",
        "",
        f"Contact conseiller : conseiller.bellecour@exemple.fr   ·   Ligne directe : {BANK['phone']}",
        "Messagerie du titulaire : a.delaunay@exemple.fr",
    ], size=9, leading=13)

    p.text(40, 40, "Document fictif généré pour la démonstration : aucune donnée réelle.", 8)
    return [p]


def employment_contract() -> list[Page]:
    hire = NEW_HIRE
    first = Page()
    top = A4[1]
    first.text(40, top - 55, "CONTRAT DE TRAVAIL À DURÉE INDÉTERMINÉE", 15, bold=True)

    y = first.paragraph(40, top - 90, ["Entre les soussignés :"], size=10)
    first.text(40, y - 4, EMPLOYER["name"], 10, bold=True)
    y = first.paragraph(40, y - 18, [
        f"société par actions simplifiée, {EMPLOYER['street']}, {EMPLOYER['city']},",
        f"immatriculée sous le numéro SIRET {grouped(EMPLOYER['siret'], [3, 3, 3, 5])},",
        "représentée par Mme Hélène VASSEUR, directrice des ressources humaines,",
        "ci-après « l'Employeur »,",
        "",
        "et",
    ], size=10)
    first.text(40, y - 4, hire["name"], 10, bold=True)
    y = first.paragraph(40, y - 18, [
        f"né le {hire['birth']}, demeurant {hire['street']}, {hire['city']},",
        f"numéro de sécurité sociale {grouped(hire['nir'], [1, 2, 2, 2, 3, 3, 2])},",
        "ci-après « le Salarié ».",
        "",
        "Il a été convenu ce qui suit.",
    ], size=10)

    articles = [
        ("Article 1 - Engagement", [
            "Le Salarié est engagé à compter du 4 janvier 2027 en qualité d'ingénieur logiciel,",
            "statut cadre, position 2.2, coefficient 130 de la convention collective Syntec.",
        ]),
        ("Article 2 - Période d'essai", [
            "Le présent contrat ne deviendra définitif qu'à l'issue d'une période d'essai de quatre mois,",
            "renouvelable une fois d'un commun accord.",
        ]),
        ("Article 3 - Rémunération", [
            "Le Salarié percevra une rémunération annuelle brute de 52 000 euros, versée en douze",
            "mensualités, par virement sur le compte dont il a communiqué les coordonnées :",
            f"IBAN {in_fours(mistyped(hire['iban']))}.",
        ]),
        ("Article 4 - Lieu de travail", [
            f"Le Salarié exercera ses fonctions au siège de la société, {EMPLOYER['street']}, {EMPLOYER['city']}.",
        ]),
    ]
    y -= 6
    for heading, lines in articles:
        first.text(40, y, heading, 10, bold=True)
        y = first.paragraph(40, y - 15, lines, size=10) - 8
    first.text_right(555, 30, "Page 1 / 2", 8)

    second = Page()
    y = top - 60
    articles = [
        ("Article 5 - Frais professionnels", [
            "Une carte affaires est mise à la disposition du Salarié pour ses frais de déplacement :",
            f"carte Visa n° {in_fours(hire['card'])}, à restituer au départ du Salarié.",
            "Son usage est strictement réservé aux dépenses professionnelles.",
        ]),
        ("Article 6 - Confidentialité", [
            "Le Salarié s'engage à ne divulguer aucune information relative à la société, à ses clients",
            "ou à ses fournisseurs, pendant la durée du contrat et après sa rupture.",
        ]),
        ("Article 7 - Coordonnées", [
            "Toute correspondance relative au présent contrat sera adressée :",
            f"pour l'Employeur, au service des ressources humaines : rh@exemple.fr, {EMPLOYER['phone']} ;",
            f"pour le Salarié : {hire['email']}, {hire['phone']}.",
        ]),
    ]
    for heading, lines in articles:
        second.text(40, y, heading, 10, bold=True)
        y = second.paragraph(40, y - 15, lines, size=10) - 8

    y -= 20
    second.text(40, y, "Fait à Lyon, le 1er décembre 2026, en deux exemplaires originaux.", 10)
    y -= 40
    second.text(40, y, "Pour l'Employeur", 10, bold=True)
    second.text(330, y, "Le Salarié", 10, bold=True)
    second.text(40, y - 15, "Hélène VASSEUR", 10)
    second.text(330, y - 15, f"{hire['name']} (« lu et approuvé »)", 10)
    second.rect(40, y - 95, 200, 65, stroke=True)
    second.rect(330, y - 95, 200, 65, stroke=True)

    second.text(40, 40, "Document fictif généré pour la démonstration : aucune donnée réelle.", 8)
    second.text_right(555, 30, "Page 2 / 2", 8)
    return [first, second]


def main():
    for value in (EMPLOYEE["iban"], NEW_HIRE["iban"]):
        assert iban_passes(value)
    assert luhn_passes(EMPLOYER["siret"]) and luhn_passes(NEW_HIRE["card"])
    write_pdf(HERE / "bulletin_de_paie.pdf", payslip(), "Bulletin de paie")
    write_pdf(HERE / "rib.pdf", rib(), "Relevé d'identité bancaire")
    write_pdf(HERE / "contrat_de_travail.pdf", employment_contract(), "Contrat de travail")
    print("Wrote bulletin_de_paie.pdf, rib.pdf, contrat_de_travail.pdf to", HERE)


if __name__ == "__main__":
    main()
