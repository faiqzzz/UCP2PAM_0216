const express = require('express');
const router = express.Router();

const authRoutes = require('./auth.routes');
const hewanRoutes = require('./hewan.routes');

router.use('/auth', authRoutes);
router.use('/hewan', hewanRoutes);

module.exports = router;