package controller;

import com.google.gson.*;
import javax.servlet.*;
import javax.servlet.http.*;
import javax.servlet.annotation.WebServlet;
import java.io.*;
import java.util.*;
import controller.Message;
import controller.MessageDAO;

@WebServlet("/MessagesServlet")
public class MessagesServlet extends HttpServlet {

    private MessageDAO messageDAO;

    @Override
    public void init() throws ServletException {
        messageDAO = new MessageDAO();
    }

    // ─────────────────────────────────────────────────────────────
    //  GET  — getConversations | getChatHistory
    // ─────────────────────────────────────────────────────────────
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        PrintWriter out = response.getWriter();

        Integer userId = (Integer) request.getSession().getAttribute("user_id");
        if (userId == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"error\":\"Not logged in\"}");
            return;
        }

        String action = request.getParameter("action");

        try {
            if ("getConversations".equals(action)) {
                // ── Return list of conversations for the sidebar ──
                List<Map<String, Object>> conversations = messageDAO.getConversations(userId);

                JsonArray arr = new JsonArray();
                for (Map<String, Object> conv : conversations) {
                    JsonObject obj = new JsonObject();
                    obj.addProperty("otherUserId",   (int)    conv.get("otherUserId"));
                    obj.addProperty("fullName",       (String) conv.get("fullName"));
                    obj.addProperty("email",          (String) conv.get("email"));
                    obj.addProperty("lastMessage",    (String) conv.get("lastMessage"));
                    obj.addProperty("lastMessageAt",  (String) conv.get("lastMessageAt"));
                    arr.add(obj);
                }
                out.print(arr.toString());

            } else if ("getChatHistory".equals(action)) {
                // ── Return messages for a specific conversation ──
                String otherUserIdParam = request.getParameter("otherUserId");
                if (otherUserIdParam == null) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    out.print("{\"error\":\"Missing otherUserId parameter\"}");
                    return;
                }
                int otherUserId = Integer.parseInt(otherUserIdParam);
                List<Message> messages = messageDAO.getChatHistory(userId, otherUserId);

                JsonArray arr = new JsonArray();
                for (Message msg : messages) {
                    JsonObject obj = new JsonObject();
                    obj.addProperty("senderId",    msg.getSenderId());
                    obj.addProperty("recipientId", msg.getRecipientId());
                    obj.addProperty("messageText", msg.getMessageText());
                    obj.addProperty("sentAt",      msg.getSentAt());
                    arr.add(obj);
                }
                out.print(arr.toString());

            } else {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"error\":\"Invalid action. Supported: getConversations, getChatHistory\"}");
            }

        } catch (NumberFormatException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"error\":\"Invalid otherUserId value\"}");
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"error\":\"Server error: " + e.getMessage() + "\"}");
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  POST — sendMessage | startNewChat
    //  Reads FormData parameters (NOT a JSON body)
    // ─────────────────────────────────────────────────────────────
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        PrintWriter out = response.getWriter();

        Integer userId = (Integer) request.getSession().getAttribute("user_id");
        if (userId == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"status\":\"error\",\"message\":\"Not logged in\"}");
            return;
        }

        // FormData fields come via getParameter(), NOT via getReader()
        String action = request.getParameter("action");

        try {
            if ("sendMessage".equals(action)) {
                // ── Send a message to another user ──
                String recipientIdParam = request.getParameter("recipientId");
                String messageText      = request.getParameter("messageText");

                if (recipientIdParam == null || messageText == null || messageText.trim().isEmpty()) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    out.print("{\"status\":\"error\",\"message\":\"Missing recipientId or messageText\"}");
                    return;
                }

                int recipientId = Integer.parseInt(recipientIdParam);
                boolean saved   = messageDAO.saveMessage(userId, recipientId, messageText.trim());

                JsonObject resp = new JsonObject();
                resp.addProperty("status", saved ? "success" : "error");
                if (!saved) resp.addProperty("message", "Failed to save message");
                out.print(resp.toString());

            } else if ("startNewChat".equals(action)) {
                // ── Look up a user by email and return their id + name ──
                String recipientEmail = request.getParameter("recipientEmail");

                if (recipientEmail == null || recipientEmail.trim().isEmpty()) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    out.print("{\"status\":\"error\",\"message\":\"Missing recipientEmail\"}");
                    return;
                }

                Map<String, Object> recipient = messageDAO.getUserByEmail(recipientEmail.trim());

                JsonObject resp = new JsonObject();
                if (recipient == null) {
                    resp.addProperty("status",  "error");
                    resp.addProperty("message", "No user found with that email address");
                } else {
                    int recipientId = (int) recipient.get("id");
                    if (recipientId == userId) {
                        resp.addProperty("status",  "error");
                        resp.addProperty("message", "You cannot chat with yourself");
                    } else {
                        resp.addProperty("status",        "success");
                        resp.addProperty("recipientId",   recipientId);
                        resp.addProperty("recipientName", (String) recipient.get("fullName"));
                    }
                }
                out.print(resp.toString());

            } else {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"status\":\"error\",\"message\":\"Invalid action. Supported: sendMessage, startNewChat\"}");
            }

        } catch (NumberFormatException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"status\":\"error\",\"message\":\"Invalid recipientId value\"}");
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"status\":\"error\",\"message\":\"Server error: " + e.getMessage() + "\"}");
        }
    }
}