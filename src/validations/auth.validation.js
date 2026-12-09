const { body } = require('express-validator');

exports.register = [
  body('username')
    .trim()
    .notEmpty().withMessage('Username wajib diisi')
    .isLength({ min: 3 }).withMessage('Username minimal 3 karakter')
    .custom((value) => {
      if (/\s/.test(value)) {
        throw new Error('Username tidak boleh mengandung spasi');
      }
      return true;
    }),
  body('email').isEmail().withMessage('Format email salah').normalizeEmail(),
  body('password').isLength({ min: 8 }).withMessage('Password minimal 8 karakter'),
];