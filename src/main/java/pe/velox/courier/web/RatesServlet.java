package pe.velox.courier.web;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ejb.EJB;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import pe.velox.courier.security.Access;
import pe.velox.courier.service.CatalogService;

@WebServlet(urlPatterns="/api/tarifas/*")
public class RatesServlet extends ApiServlet {
    @EJB CatalogService catalog;
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws IOException{
        try{Access.user(req);String[] p=pathParts(req.getPathInfo());
            if(p.length==0)ok(res,catalog.rates());else if(p.length==1&&"zonas".equals(p[0]))ok(res,catalog.zones());
            else throw new ApiException(404,"Recurso no encontrado");}catch(Throwable e){fail(res,e);}}
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res)throws IOException{
        try{Access.operator(req);JsonNode d=body(req);int id=catalog.saveRate(null,text(d,"distrito"),text(d,"zona"),
                decimal(d,"delivery"),decimal(d,"moto"));created(res,Map.of("id",id));}catch(Throwable e){fail(res,e);}}
    @Override protected void doPut(HttpServletRequest req,HttpServletResponse res)throws IOException{
        try{Access.operator(req);int id=Math.toIntExact(idFromPath(req.getPathInfo(),0));JsonNode d=body(req);
            catalog.saveRate(id,text(d,"distrito"),text(d,"zona"),decimal(d,"delivery"),decimal(d,"moto"));success(res);
        }catch(Throwable e){fail(res,e);}}
    @Override protected void doDelete(HttpServletRequest req,HttpServletResponse res)throws IOException{
        try{String[] p=pathParts(req.getPathInfo());int id=Math.toIntExact(idFromPath(req.getPathInfo(),0));
            if(p.length==2&&"permanente".equals(p[1])){Access.admin(req);catalog.deleteRate(id);}
            else if(p.length==1){Access.operator(req);catalog.disableRate(id);}else throw new ApiException(404,"Recurso no encontrado");
            success(res);}catch(Throwable e){fail(res,e);}}
}
