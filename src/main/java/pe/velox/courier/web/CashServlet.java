package pe.velox.courier.web;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ejb.EJB;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import pe.velox.courier.security.Access;
import pe.velox.courier.service.CashService;

@WebServlet(urlPatterns="/api/caja/*")
public class CashServlet extends ApiServlet {
    @EJB CashService cash;
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws IOException{
        try{Access.office(req);String[] p=pathParts(req.getPathInfo());LocalDate from=parse(req.getParameter("desde"));
            LocalDate to=parse(req.getParameter("hasta"));
            if(p.length==1&&"tiendas".equals(p[0]))ok(res,cash.stores(from,to));
            else if(p.length==1&&"liquidez".equals(p[0]))ok(res,cash.liquidity(from,to));
            else if(p.length==1&&"motorizados".equals(p[0]))ok(res,cash.couriers());
            else throw new ApiException(404,"Recurso no encontrado");}catch(Throwable e){fail(res,e);}}
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res)throws IOException{
        try{Access.operator(req);String[] p=pathParts(req.getPathInfo());JsonNode d=body(req);
            if(p.length==2&&"tiendas".equals(p[0])&&"pagar".equals(p[1]))
                cash.payStore(requiredInteger(d,"id_tienda"),requiredDate(d,"fecha"));
            else if(p.length==2&&"motorizados".equals(p[0])&&"pagar".equals(p[1]))
                cash.payCourier(requiredInteger(d,"id_motorizado"),requiredDate(d,"fecha"));
            else throw new ApiException(404,"Recurso no encontrado");success(res);}catch(Throwable e){fail(res,e);}}
    private int requiredInteger(JsonNode node,String field){Integer value=integer(node,field);
        if(value==null||value<=0)throw new ApiException(400,"El campo "+field+" es obligatorio");return value;}
    private LocalDate requiredDate(JsonNode node,String field){LocalDate value=date(node,field);
        if(value==null)throw new ApiException(400,"El campo "+field+" es obligatorio");return value;}
    private LocalDate parse(String value){if(value==null||value.isBlank())return null;
        try{return LocalDate.parse(value);}catch(Exception e){throw new ApiException(400,"Fecha invalida");}}
}
