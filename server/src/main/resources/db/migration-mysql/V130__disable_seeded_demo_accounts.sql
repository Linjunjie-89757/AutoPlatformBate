UPDATE tb_sys_user
SET status = 0
WHERE id IN (1, 2, 3, 4, 5)
  AND username IN ('zhangli', 'chennan', 'liping', 'zhaofeng', 'wangxin')
  AND password = '{noop}123456';
