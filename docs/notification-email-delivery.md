# Publication emails

Publication events dispatch asynchronously after the database transaction commits. A rolled-back publish does not send email.

| Action | Email recipients |
| --- | --- |
| Publish homework or send a homework reminder | Students and family contacts in the class and academic year, plus its class teacher and teachers assigned to the subject |
| Activate/publish an exam | The same class, family, and subject teacher audience |
| Publish exam results | The same audience receives an availability notice; marks are not included in email |
| Create study material | The same class, family, and subject teacher audience |
| Publish a calendar announcement, event, holiday, or other entry for selected classes | Students/families and teachers assigned to those classes, in the entry's academic year |
| Publish a school-wide calendar entry | Active school users and active students/family contacts |
| Mark students absent | Only the absent students and their parent/guardian contacts; teachers and other students are excluded |
| Request teacher leave / decide a leave request | School administrators / the requesting teacher respectively |

Teacher assignments must belong to the same school as the recipient and event. Inactive users, assignments for other classes, and assignments for a different academic year are excluded. Assignments without a year apply across years. Subject-specific events include the class teacher, class-level assignments, and matching subject assignments. Email addresses are trimmed and deduplicated without regard to case.

Editing an already active exam or setting an already published calendar entry to Published does not send another publication email. Explicit homework reminders still send a new reminder.

Each attempted email records `recipient_email` and `recipient_mode` in the notification's `extra_data`, with its `email_sent` status. Logs report recipient, success, and failure counts, or warn when no recipients were found. A successful send means the SMTP sender accepted the message; inbox delivery is not verified. Failed sends are recorded and logged; this flow has no automatic retry queue.

These changes apply to new publication actions. They do not resend historical notifications. Notification records created through other flows are not automatically converted into emails.
