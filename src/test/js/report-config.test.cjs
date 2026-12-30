const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const source = fs.readFileSync(path.join(__dirname,
  '../../main/app/documents/document-generation.js'), 'utf8');
const reportGroups = new Function('selectedTemplate',
  source.slice(source.indexOf('  function reportSchema()'), source.indexOf('  function isExcelReportTemplate()'))
    + '\nreturn reportGroups();');

test('legacy preschool activity groups offer class skills and require a selection', () => {
  const groups = reportGroups({ title: 'report-cards/preschool', schema_data: { config: {
    skills: { StandardSkills: { type: 'skill', label: 'Activities', required: false } },
  } } });
  assert.equal(groups.skills[0].level, 'class');
  assert.equal(groups.skills[0].required, true);
  assert.deepEqual(groups.exams, []);
});

test('preschool templates without usable schema still offer assessments instead of exams', () => {
  const groups = reportGroups({ title: 'preschool' });
  assert.equal(groups.skills.length, 1);
  assert.equal(groups.skills[0].key, 'StandardSkills');
  assert.equal(groups.skills[0].level, 'class');
  assert.deepEqual(groups.exams, []);
});

test('other report templates keep their declared skill scopes and optional selections', () => {
  const groups = reportGroups({ title: 'standard2026', schema_data: { config: {
    skills: { conduct: { type: 'skill', level: 'school', required: false } },
    exams: { annual: { required: true } },
  } } });
  assert.equal(groups.skills[0].level, 'school');
  assert.equal(groups.skills[0].required, false);
  assert.equal(groups.exams[0].key, 'annual');
});
