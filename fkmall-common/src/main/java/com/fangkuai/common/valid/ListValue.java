package com.fangkuai.common.valid;

/*
 * 【必须是 jakarta.validation】项目是 Spring Boot 3，Hibernate Validator 7 只认
 * jakarta.validation.*，老坐标 javax.validation.* 的注解它根本不扫。
 * 原来这里是 javax，导致 @ListValue 一直没生效（能编译是因为 common/pom.xml 里
 * 硬引了 javax.validation:validation-api:2.0.1，编译器认得、校验器不认）。
 */
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.*;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * @Description: 自定义注解规则
 * @Created: with IntelliJ IDEA.
 * @author: 夏沫止水
 * @createTime: 2020-05-27 17:48
 **/

@Documented
@Constraint(validatedBy = { ListValueConstraintValidator.class })
@Target({ METHOD, FIELD, ANNOTATION_TYPE, CONSTRUCTOR, PARAMETER, TYPE_USE })
@Retention(RUNTIME)
public @interface ListValue {

    /*
     * 提示文案走 resources/ValidationMessages.properties（文件名固定，Spring 自动加载）。
     * key 里的包路径要跟着本项目的包名走，写成老的 com.xunqi... 就取不到、
     * 页面上会直接显示 "{com.fangkuai.common.valid.ListValue.message}" 这串字面量。
     */
    String message() default "{com.fangkuai.common.valid.ListValue.message}";

    Class<?>[] groups() default { };

    Class<? extends Payload>[] payload() default { };

    int[] vals() default { };

}
