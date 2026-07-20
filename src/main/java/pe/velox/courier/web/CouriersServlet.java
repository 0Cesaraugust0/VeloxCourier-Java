package pe.velox.courier.web;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ejb.EJB;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import pe.velox.courier.security.Access;
import pe.velox.courier.security.AuthenticatedUser;
import pe.velox.courier.service.CatalogService;

@WebServlet(urlPatterns = "/api/motorizados/*")
public class CouriersServlet extends ApiServlet {
    @EJB CatalogService catalog;

    @Override protected void doGet(HttpServletRequest request,HttpServletResponse response) throws IOException {
        try {
            AuthenticatedUser user=Access.user(request);
            String[] path=pathParts(request.getPathInfo());
            if(path.length==0){
                List<Map<String,Object>> couriers=catalog.listCouriers();
                if("motorizado".equals(user.rol())) couriers=couriers.stream()
                        .filter(row->((Number)row.get("id")).intValue()==valueOrMinusOne(user.idMotorizado())).toList();
                ok(response,couriers); return;
            }
            if(path.length==2 && "ordenes".equals(path[1])){
                int id=Math.toIntExact(idFromPath(request.getPathInfo(),0));
                if(!user.isOffice() && !("motorizado".equals(user.rol()) && id==valueOrMinusOne(user.idMotorizado())))
                    throw new ApiException(403,"No tienes acceso a los pedidos de este motorizado");
                ok(response,catalog.courierOrders(id,parseDate(request.getParameter("fecha")))); return;
            }
            throw new ApiException(404,"Recurso no encontrado");
        } catch(Throwable error){fail(response,error);}
    }

    @Override protected void doPost(HttpServletRequest request,HttpServletResponse response) throws IOException {
        try{Access.operator(request);JsonNode d=body(request);
            int id=catalog.saveCourier(null,text(d,"nombre"),text(d,"iniciales"),text(d,"zona"),
                    text(d,"telefono"),text(d,"yape"),text(d,"dni"),text(d,"placa"),
                    text(d,"referencia"),text(d,"color"),bool(d,"activo",true));
            created(response,Map.of("id",id));
        }catch(Throwable error){fail(response,error);}
    }

    @Override protected void doPut(HttpServletRequest request,HttpServletResponse response) throws IOException {
        try{Access.operator(request);int id=Math.toIntExact(idFromPath(request.getPathInfo(),0));JsonNode d=body(request);
            catalog.saveCourier(id,text(d,"nombre"),text(d,"iniciales"),text(d,"zona"),text(d,"telefono"),
                    text(d,"yape"),text(d,"dni"),text(d,"placa"),text(d,"referencia"),text(d,"color"),
                    bool(d,"activo",true)); success(response);
        }catch(Throwable error){fail(response,error);}
    }

    @Override protected void doDelete(HttpServletRequest request,HttpServletResponse response) throws IOException {
        try{String[] path=pathParts(request.getPathInfo());int id=Math.toIntExact(idFromPath(request.getPathInfo(),0));
            if(path.length==2 && "permanente".equals(path[1])){Access.admin(request);catalog.deleteCourier(id);}
            else if(path.length==1){Access.operator(request);catalog.disableCourier(id);}
            else throw new ApiException(404,"Recurso no encontrado"); success(response);
        }catch(Throwable error){fail(response,error);}
    }

    private LocalDate parseDate(String value){if(value==null||value.isBlank())return null;
        try{return LocalDate.parse(value);}catch(Exception e){throw new ApiException(400,"Fecha invalida");}}
    private int valueOrMinusOne(Integer value){return value==null?-1:value;}
}
