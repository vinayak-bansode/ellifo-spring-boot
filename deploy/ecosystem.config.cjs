const path = require('path');
module.exports = { apps: [{
  name: 'ellifo-spring',
  cwd: path.resolve(__dirname, '..'),
  script: 'deploy/start.sh',
  interpreter: '/bin/bash',
  exec_mode: 'fork',
  instances: 1,
  watch: false,
  autorestart: true,
  restart_delay: 5000,
  min_uptime: '30s',
  max_restarts: 10,
  kill_timeout: 30000,
  time: true
}] };
