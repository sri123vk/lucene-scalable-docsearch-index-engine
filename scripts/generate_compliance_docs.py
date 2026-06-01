from pathlib import Path
from textwrap import dedent


OUTPUT_DIR = Path(__file__).resolve().parents[1] / "sample-docs" / "compliance"
PAGES_PER_DOCUMENT = 20


DOCUMENTS = [
    {
        "file": "data-privacy-compliance-manual.txt",
        "title": "Data Privacy Compliance Manual",
        "domain": "privacy",
        "sections": [
            "Data inventory and processing purpose",
            "Consent management and lawful basis",
            "Data subject access request handling",
            "Retention, deletion, and legal hold",
            "Third-party processor due diligence",
            "Cross-border transfer controls",
            "Privacy impact assessment workflow",
            "Breach notification escalation",
            "Access review and least privilege",
            "Audit evidence collection",
        ],
    },
    {
        "file": "financial-controls-sox-policy.txt",
        "title": "Financial Controls and SOX Compliance Policy",
        "domain": "finance",
        "sections": [
            "Revenue recognition control ownership",
            "Segregation of duties",
            "Quarter-end close certification",
            "Journal entry approval workflow",
            "Vendor payment exception handling",
            "Access control over financial systems",
            "Change management for reporting logic",
            "Evidence retention for auditors",
            "Material weakness escalation",
            "Control testing and remediation",
        ],
    },
    {
        "file": "information-security-risk-standard.txt",
        "title": "Information Security Risk Management Standard",
        "domain": "security",
        "sections": [
            "Asset classification",
            "Identity and access management",
            "Vulnerability management",
            "Incident response",
            "Encryption and key management",
            "Endpoint security",
            "Cloud configuration baseline",
            "Security exception governance",
            "Business continuity planning",
            "Security metrics and reporting",
        ],
    },
    {
        "file": "vendor-risk-management-handbook.txt",
        "title": "Vendor Risk Management Handbook",
        "domain": "vendor",
        "sections": [
            "Vendor onboarding review",
            "Contractual security requirements",
            "Data processing addendum review",
            "Service level monitoring",
            "Fourth-party risk disclosure",
            "Annual due diligence refresh",
            "Termination and data return",
            "Critical supplier concentration risk",
            "Issue remediation tracking",
            "Executive risk acceptance",
        ],
    },
    {
        "file": "ai-governance-model-risk-policy.txt",
        "title": "AI Governance and Model Risk Policy",
        "domain": "ai governance",
        "sections": [
            "AI system inventory",
            "Model development documentation",
            "Training data lineage",
            "Bias and fairness assessment",
            "Human oversight controls",
            "Prompt and output monitoring",
            "Model change approval",
            "Third-party AI service review",
            "Incident and misuse reporting",
            "Retirement and archival procedure",
        ],
    },
]


def page_text(document, page_number):
    section = document["sections"][(page_number - 1) % len(document["sections"])]
    related = document["sections"][page_number % len(document["sections"])]
    return dedent(
        f"""
        Page {page_number} of {PAGES_PER_DOCUMENT}
        Section: {section}

        Purpose:
        This page defines mandatory controls for {document["domain"]} compliance. The control owner must maintain
        current evidence, verify that responsibilities are assigned, and confirm that exceptions are reviewed before
        the reporting period closes.

        Policy Requirements:
        1. The accountable team must document the business process, systems involved, data categories, and approval
           path for this control area.
        2. Evidence must include timestamps, approver identity, control result, remediation status, and a link to the
           source record. Screenshots alone are insufficient unless supported by system-generated reports.
        3. Exceptions must be classified as low, medium, high, or critical based on customer impact, regulatory impact,
           financial reporting impact, and operational resilience impact.
        4. Critical exceptions require executive acknowledgement and a remediation plan with target dates, interim
           compensating controls, and validation criteria.

        Operating Procedure:
        The control performer reviews the population, selects the required sample, validates each item against the
        policy criteria, and records pass or fail status. A reviewer independent from the performer approves the result.
        When testing fails, the issue owner opens a remediation ticket and links it to the compliance evidence package.

        Search Keywords:
        compliance, audit evidence, remediation, risk rating, exception management, approval workflow, {section},
        {related}, control owner, policy requirement, regulatory obligation, monitoring, certification.

        Example Scenario:
        During a quarterly compliance review, an auditor requests proof that {section.lower()} was performed for all
        in-scope applications. The compliance analyst exports the system record, verifies that each approval was
        completed on time, and attaches the evidence to the audit workspace. One missing approval is classified as a
        medium-risk exception because the control was completed late but before external reporting.

        AI/NLP Notes:
        This page should be useful for entity extraction, keyphrase extraction, document classification, risk labeling,
        compliance question answering, and citation-grounded retrieval. Relevant entities include control owner,
        auditor, reviewer, exception, remediation ticket, policy, system record, and executive acknowledgement.
        """
    ).strip()


def write_document(document):
    pages = [
        f"{document['title']}\nDocument Type: Compliance Policy\nTotal Pages: {PAGES_PER_DOCUMENT}\n",
    ]
    for page_number in range(1, PAGES_PER_DOCUMENT + 1):
        pages.append(page_text(document, page_number))
    content = "\n\n" + ("\n\n" + "=" * 90 + "\n\n").join(pages) + "\n"
    (OUTPUT_DIR / document["file"]).write_text(content, encoding="utf-8")


def main():
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    for document in DOCUMENTS:
        write_document(document)
    print(f"Generated {len(DOCUMENTS)} documents in {OUTPUT_DIR}")
    print(f"Each document has {PAGES_PER_DOCUMENT} page sections.")


if __name__ == "__main__":
    main()
