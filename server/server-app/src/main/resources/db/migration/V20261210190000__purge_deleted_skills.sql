DELETE r FROM skill_resource r
  JOIN skill_version v ON r.version_id = v.id
  JOIN skill_definition d ON v.skill_id = d.id
  WHERE d.status = 'DELETED';

DELETE v FROM skill_version v
  JOIN skill_definition d ON v.skill_id = d.id
  WHERE d.status = 'DELETED';

DELETE FROM skill_definition WHERE status = 'DELETED';
