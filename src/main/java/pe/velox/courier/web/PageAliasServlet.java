package pe.velox.courier.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebServlet(urlPatterns = { "/index.html", "/login.html" })
public class PageAliasServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String target = request.getServletPath().endsWith("login.html") ? "/login.jsp" : "/index.jsp";
        request.getRequestDispatcher(target).forward(request, response);
    }
}
