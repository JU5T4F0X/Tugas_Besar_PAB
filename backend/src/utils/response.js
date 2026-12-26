/**
 * Helper standar format respons JSON sesuai PRD Bagian 6.2 & AGENTS.md:
 * {
 *   "success": true | false,
 *   "message": "...",
 *   "data": {} | [] | null
 * }
 */
function sendSuccess(res, message, data = null, statusCode = 200) {
  return res.status(statusCode).json({
    success: true,
    message,
    data,
  });
}

function sendError(res, message, statusCode = 400, data = null) {
  return res.status(statusCode).json({
    success: false,
    message,
    data,
  });
}

module.exports = {
  sendSuccess,
  sendError,
};
