package vn.rikkei.cinemabox.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCustomerRequest( @NotBlank(message = "Ho ten khong duoc de trong")
                                     @Size(max = 100, message = "Ho ten toi da 100 ki tu")
                                     String fullName,
                                     @NotBlank(message = "email khong duoc de trong")
                                     @Email(message = "Email khong dung dinh dang")
                                     @Size(max = 150, message = "Email khong duoc qua 100 ki tu")
                                     String email,
                                     @Pattern(regexp = "0[0-9]{9}$", message = "So dien thoai 10 chu so bat dau tu chu so 0")
                                     String phone,
                                     @Pattern(regexp = "^(STANDARD|GOLD)$", message = "Loai khach hang phai la STANDARD hoac GOLD")
                                     String member_level) {

}

