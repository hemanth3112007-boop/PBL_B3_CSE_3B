from docx import Document
from docx.shared import Inches, Pt, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_CELL_VERTICAL_ALIGNMENT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from pathlib import Path

OUT = Path('reports/SkillLoop_AI_Project_Vision_Report.docx')
OUT.parent.mkdir(exist_ok=True)
doc = Document()
sec = doc.sections[0]
sec.page_width, sec.page_height = Inches(8.5), Inches(11)
sec.top_margin = sec.bottom_margin = Inches(.7)
sec.left_margin = sec.right_margin = Inches(.9)

def font_style(name, size, bold=False):
    st = doc.styles[name]
    st.font.name = 'Times New Roman'
    st.font.size = Pt(size)
    st.font.bold = bold
    st.font.color.rgb = RGBColor(0,0,0)
    st.paragraph_format.space_after = Pt(4)
    st.paragraph_format.line_spacing = 1.05
    rfonts=st.element.rPr.rFonts
    for key in ('asciiTheme','hAnsiTheme','eastAsiaTheme','csTheme'):
        rfonts.attrib.pop(qn('w:'+key), None)
    for key in ('ascii','hAnsi','eastAsia','cs'):
        rfonts.set(qn('w:'+key), 'Times New Roman')
    return st

normal=font_style('Normal', 10.5)
title=font_style('Title', 18, True)
title.paragraph_format.space_after=Pt(13)
for border in title.element.xpath('./w:pPr/w:pBdr/w:bottom'):
    border.set(qn('w:val'),'nil')
for n,s in [('Heading 1',15),('Heading 2',12)]:
    st=font_style(n,s,True)
    st.paragraph_format.space_before=Pt(10 if n=='Heading 1' else 6)
    st.paragraph_format.keep_with_next=True

def p(text='', style=None):
    return doc.add_paragraph(text, style)
def h(text, level=1):
    doc.add_heading(text, level)
def bullet(text):
    doc.add_paragraph(text, 'List Bullet')
def number(text):
    doc.add_paragraph(text, 'List Number')
def table(headers, rows, widths=None):
    t=doc.add_table(rows=1, cols=len(headers))
    t.alignment=WD_TABLE_ALIGNMENT.CENTER
    t.style='Table Grid'
    for i,x in enumerate(headers):
        t.rows[0].cells[i].text=x
    for row in rows:
        cells=t.add_row().cells
        for i,x in enumerate(row): cells[i].text=x
    for ridx,row in enumerate(t.rows):
        for i,c in enumerate(row.cells):
            c.vertical_alignment=WD_CELL_VERTICAL_ALIGNMENT.TOP
            if widths: c.width=Inches(widths[i])
            for pp in c.paragraphs:
                pp.paragraph_format.space_after=Pt(3)
                for run in pp.runs:
                    run.font.name='Times New Roman'
                    run.font.size=Pt(9)
                    if ridx==0: run.bold=True
        if ridx==0:
            trPr=row._tr.get_or_add_trPr()
            repeat=OxmlElement('w:tblHeader'); repeat.set(qn('w:val'),'true');trPr.append(repeat)
    doc.add_paragraph().paragraph_format.space_after=Pt(0)
    return t

p('SkillLoop AI: Project Vision and AI Use', 'Title')
p('Product concept report | 9 December 2026')

h('Executive summary')
p('SkillLoop AI is proposed as a company platform that maintains trustworthy employee profiles, supports private career development, and helps employers staff projects and plan training. An employee’s public professional record grows from a resume into a timeline of skills, courses, certificates, project work and results. Claims carry visible evidence and verification status. The same employee can privately explore other roles and learning options without exposing that activity to the employer.')
p('Employers define current and upcoming projects and the skills each role needs. The platform compares those needs with employee evidence, recommends suitable people, explains partial matches, and proposes training before assignment. Managers make the decisions. Administrators oversee records, verification, courses, outcomes and aggregate analytics. AI performs document interpretation and evidence-based analysis; software rules govern permissions, deadlines, workflow states and audit records.')

h('1. Product scope and principles')
bullet('One connected record: resume corrections, verified credentials, course progress and project results update the profile and relevant analyses.')
bullet('Clear trust labels: self-reported, extracted, employer-confirmed, independently verified, rejected or disputed information must remain distinguishable.')
bullet('Employee privacy: independent job searches, target roles, exploratory comparisons and private recommendations are invisible to employers by default.')
bullet('Explainable recommendations: show the requirements, evidence, gaps and uncertainty behind a match; no unexplained “fit” score or automatic personnel decision.')
bullet('Real accounts: registration creates a blank employee record. Populated demo accounts are marked as demo data and never copied to a new user.')
p('The entry experience begins with a dedicated sign-in page and a registration option. Demo accounts illustrate employee, employer and administrator journeys. A visual campus may remain as an optional product experience, but it does not replace sign-in or the core workflows.')

h('2. Users and information access')
table(['Role','Can access and act on','Must not access'],[
('Employee','Own professional profile, resume corrections, training, certificates, assigned learning, private career exploration and submitted evidence.','Other employees’ records; employer management data unless shared; other people’s private exploration.'),
('Employer or manager','Authorized employee professional profiles; projects and role requirements; staffing comparisons; assigned training and submitted results.','Employees’ private searches, exploratory target roles and unsubmitted private analyses.'),
('Administrator or staff','Account and course administration, verification queues, authorized records, aggregate analytics and recommendation review.','Private career exploration except a narrowly defined, separately authorized support process.')
],[1.3,2.6,2.7])
p('Employer-visible profile fields should be defined explicitly and enforced by the backend, not hidden only in the interface. Access to sensitive records should be logged. The employee should know when an item is being submitted to the employer-visible record.')

h('3. Employee journey')
h('Profile, resume and portfolio',2)
p('A new employee starts with an empty account. They upload a PDF, DOCX, TXT or Markdown resume. The system extracts skills, education, experience, projects and certificates, then presents those fields for correction. The saved information forms a structured portfolio with a chronological course and project timeline. Each entry displays its source and verification status. Resume quality feedback can identify missing sections or formatting problems, but must distinguish presentation advice from proof of a skill.')
h('Job exploration and bridge roadmap',2)
p('In a private workspace, the employee enters a company and target role or pastes a job description. Requirements are extracted and compared with the employee’s evidenced skills. A skill-gap report identifies matched, missing and uncertain requirements, with a readiness measure whose calculation is visible. A bridge roadmap then suggests courses and practice tasks, tracked from Not Started to In Progress to Completed. Newly verified learning can trigger a fresh comparison. Private searches and exploratory results never enter the employer view automatically.')
h('Assigned training and outcomes',2)
p('If an employer assigns training for a project role, the employee sees its rationale, deadline, milestones and required evidence. The employee records progress and uploads a certificate, assessment or work sample. The resulting achievement enters the employer-visible profile only through the agreed submission and verification workflow. The dashboard summarizes resume status, enrolled and assigned courses, roadmap progress and relevant project or employment updates.')

h('4. Employer project and staffing journey')
number('Create a project record with status, dates, team needs and one or more roles. Define required and preferred skills, proficiency, experience, availability and constraints for each role.')
number('Review candidate recommendations based on authorized professional records. Show supporting profile entries and whether each is verified, confirmed, pending or self-reported.')
number('Compare candidates against the same requirements. Show strengths, gaps, uncertainty and relevant project outcomes; avoid ranking people by an unexplained single number.')
number('For partial matches, propose a course or practice plan tied to the missing requirement. A manager may assign it with a deadline and completion criteria.')
number('Review submitted learning results and refreshed evidence, then decide whether to assign or move the employee. Keep the human decision and its rationale in an audit trail.')
p('The system can recommend a switch in project role when requirements change or new verified skills appear. It should recalculate recommendations when a project, availability or profile changes, and show when an analysis was last run.')

h('5. Administration, verification and analytics')
p('Administrators manage employee or trainee records, courses, batches or cohorts where applicable, imports, exports and access rights. A resume intelligence view lets authorized staff test extraction on an isolated sample and inspect a selected record without silently altering the employee’s saved data. A verification queue tracks requests, evidence, status changes and conflicts.')
p('Aggregate analytics should answer operational questions: Which projects have unfilled skills? Which assigned courses improve readiness? Which skills are scarce across teams? Which credentials remain unverified? Where useful to the organization, retain the earlier institute-oriented measures such as placement, 3/6/12-month follow-ups, retention, salary bands, districts and cohort scorecards. Those measures need an explicit scope and data source; they should not be presented as company staffing metrics by default.')
p('AI-generated curriculum or training improvements should move through Proposed, Under Review, Approved and Implemented states. Approval belongs to authorized people, with the supporting data and decision recorded.')

h('6. Credential and claim verification')
table(['Stage','Expected behavior'],[
('Submission','Capture claim type, issuer, dates, certificate ID if present, document, employee consent and visibility choice.'),
('Initial checks','Validate required fields and document integrity; attempt official issuer API or verification-page checks where supported.'),
('Authority request','When needed, send a verification request to a known official email address or phone number. Record delivery, response and authentication of the responder.'),
('Employer confirmation','Allow an authorized employer to confirm facts within its knowledge; label that status separately from independent issuer verification.'),
('Exception handling','Track nonresponse, contradictory records, expired credentials, rejection and employee appeal. Keep prior evidence and status history.'),
('Publication','Display the claim with its precise trust status. Recheck time-sensitive claims when appropriate; do not let AI alone mark a claim verified.')
],[1.45,5.15])
p('Email and text responses are evidence only if the authority’s identity and channel are established. An address or phone number supplied solely by the claimant is insufficient on its own. Verification requests must avoid sharing unnecessary personal information.')

h('7. Where AI adds value')
table(['Capability','Recommended AI use','Guardrail'],[
('Resume and document understanding','Extract and normalize skills, education, experience, projects and course details from varied formats.','Employee reviews corrections; store document source and extraction confidence.'),
('Role and project requirement parsing','Turn job descriptions and project briefs into structured required and preferred criteria.','Manager reviews ambiguous or inferred requirements.'),
('Skill matching and gap analysis','Relate equivalent skills, compare evidence with criteria and explain missing or uncertain requirements.','Use defined scoring logic; distinguish inferred, self-reported and verified evidence.'),
('Learning recommendations','Suggest courses and practice tasks tied to specific gaps, level, time available and current industry demand.','Use dated, checkable course and market sources; verify availability and cost.'),
('Project staffing','Recommend candidate-role combinations and training paths for partial matches.','Human approval; no hidden use of private exploration or unsupported personal traits.'),
('Aggregate insights','Detect recurring skill gaps and propose course or curriculum improvements.','Use permitted aggregate data; review small groups to avoid exposing individuals.')
],[1.45,2.6,2.55])
p('AI is not the right tool for sign-in, permissions, course deadlines, workflow transitions, audit logs, certificate status or arithmetic based on agreed formulas. Those functions need deterministic application logic. AI should analyze the evidence; the application should enforce the rules.')

h('8. Suggested technical design')
p('Keep separate stores or access boundaries for (a) the employer-visible professional record, (b) private exploration history, and (c) employer project and decision records. Core entities include account, employee profile, resume and extracted fact, skill claim, evidence, verification request, course enrollment, assigned training, project, project role, assignment, outcome, job requirement, AI analysis and audit event. Every analysis should reference the data versions and sources used so a later profile update can invalidate or refresh it.')
p('A staged analysis pipeline can parse documents, normalize skills, extract role requirements, retrieve relevant employee evidence, calculate transparent match components and generate a plain-language explanation. Use external trend and course data only through source integrations with retrieval dates. Evaluate extraction accuracy, recommendation relevance, fairness across employee groups, privacy leaks and false verification claims using representative test cases. Maintain a way for employees and managers to challenge or correct results.')

h('9. Delivery sequence and success measures')
table(['Phase','Deliverable','Proof it works'],[
('1. Foundation','Sign-in and registration; roles; empty new account; demo accounts; profile and privacy boundaries.','New accounts are isolated; employer APIs cannot return private exploration.'),
('2. Trusted record','Resume upload and correction; portfolio timeline; courses; evidence and verification workflow.','A correction persists; each claim shows its source and status; failed checks remain visible.'),
('3. Employee guidance','Private role search, requirement extraction, gap report and connected roadmap.','A saved change to skills or requirements refreshes the analysis; no invented scores.'),
('4. Employer staffing','Project requirements, candidate comparison, assignment recommendation and employer-assigned training.','Recommendation cites evidence; completion evidence changes eligibility; manager confirms assignment.'),
('5. Intelligence and analytics','Live organization metrics, trend sources and reviewed improvement recommendations.','Metrics trace to records; AI suggestions carry source, date, review state and evaluation results.')
],[1.1,2.75,2.75])
p('An end-to-end demonstration should show a blank employee account becoming a reviewed profile, a claim moving through verification, a private role comparison remaining invisible to the employer, a project staffing recommendation, a training assignment, completion evidence and a revised staffing decision. A separate populated demo account can show a mature timeline immediately.')

h('10. Decisions to settle before implementation')
bullet('Is the main customer a single employer, multiple employers, a training institute, or a company with an associated institute? This determines who owns records and how cohort and placement metrics fit.')
bullet('Which professional fields are always employer-visible, which require employee submission, and can an employee withdraw visibility after a project decision?')
bullet('Who may initiate verification requests, which authorities may be contacted, and what evidence is sufficient for each verification status?')
bullet('What counts as course completion and project readiness: certificate, assessment, manager review, demonstrated work, or a combination?')
bullet('Which industry and course data sources will be used, and how often must they be refreshed?')
p('These are product decisions, not reasons to hard-code a demo workflow. The core design can proceed with explicit provisional assumptions and revise them when the answers are confirmed.')

footer=sec.footer.paragraphs[0]
footer.alignment=WD_ALIGN_PARAGRAPH.CENTER
footer.add_run('SkillLoop AI project vision')
doc.save(OUT)
print(OUT.resolve())
