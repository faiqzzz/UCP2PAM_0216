const { body } = require('express-validator');

exports.createHewan = [
  body('nama').trim().escape().notEmpty().withMessage('Nama hewan wajib diisi'),
  body('jenis').trim().escape().notEmpty(),
  body('harga').isNumeric().withMessage('Harga harus berupa angka').custom(val => val > 0),
  body('tanggal_lahir').isDate().withMessage('Format tanggal salah (YYYY-MM-DD)'),
];