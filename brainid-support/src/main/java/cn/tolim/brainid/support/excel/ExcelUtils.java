package cn.tolim.brainid.support.excel;

import cn.tolim.brainid.support.validation.ValidationHelp;
import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.metadata.Head;
import com.alibaba.excel.support.ExcelTypeEnum;
import com.alibaba.excel.write.metadata.style.WriteCellStyle;
import com.alibaba.excel.write.style.HorizontalCellStyleStrategy;
import jakarta.servlet.http.HttpServletResponse;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.springframework.util.JdkIdGenerator;

public class ExcelUtils {

  public static void writeExcelTemplate(
      HttpServletResponse response, List<?> data, String fileName, String sheetName, Class<?> clazz)
      throws Exception {

    WriteCellStyle headWriteCellStyle = new WriteCellStyle();

    headWriteCellStyle.setHorizontalAlignment(HorizontalAlignment.CENTER);

    WriteCellStyle contentWriteCellStyle = new WriteCellStyle();

    contentWriteCellStyle.setHorizontalAlignment(HorizontalAlignment.LEFT);
    HorizontalCellStyleStrategy horizontalCellStyleStrategy =
        new HorizontalCellStyleStrategy(headWriteCellStyle, contentWriteCellStyle);

    EasyExcel.write(getOutputStream(fileName, response), clazz)
        .excelType(ExcelTypeEnum.XLSX)
        .sheet(sheetName)
        .registerWriteHandler(horizontalCellStyleStrategy)
        .doWrite(data);
  }

  private static OutputStream getOutputStream(String fileName, HttpServletResponse response)
      throws Exception {
    fileName = URLEncoder.encode(fileName, "UTF-8");
    response.setContentType("application/vnd.ms-excel");
    response.setCharacterEncoding("utf8");
    response.setHeader("Content-Disposition", "attachment;filename=" + fileName + ".xlsx");
    return response.getOutputStream();
  }

  public static List<DataImportFailReason> validation(Object data, AnalysisContext context) {

    List<DataImportFailReason> error = new ArrayList<>();

    HashMap<String, String> propertyMap = new HashMap<>(16);

    for (Map.Entry<Integer, Head> m :
        context.currentReadHolder().excelReadHeadProperty().getHeadMap().entrySet()) {

      List<String> nameList = m.getValue().getHeadNameList();
      propertyMap.put(m.getValue().getField().getName(), nameList.get(nameList.size() - 1));
    }

    Integer index = context.readRowHolder().getRowIndex();

    ValidationHelp.ValidationResult result = ValidationHelp.validateEntity(data);

    if (result.isHasErrors()) {

      Map<String, String> errorMsg = result.getErrorMsg();

      for (Map.Entry<String, String> m : errorMsg.entrySet()) {

        DataImportFailReason build = DataImportFailReason.builder().build();
        build.setId(new JdkIdGenerator().generateId().toString());

        build.setRow(index);

        build.setName(propertyMap.get(m.getKey()));

        build.setReason(errorMsg.get(m.getKey()));
        error.add(build);
      }
    }
    return error;
  }
}
