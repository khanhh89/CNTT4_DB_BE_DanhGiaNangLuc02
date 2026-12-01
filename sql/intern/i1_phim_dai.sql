-- I1. Phim chính kịch, hài dài từ 100 phút (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select title, genre, duration_min from movies where genner in ('DRAMA', 'COMEDY') and duration_in >=100 order by duration_min desc , title asc ;
