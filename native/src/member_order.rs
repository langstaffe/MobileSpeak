use std::cmp::Ordering;

/// Locale-independent natural order. UTF-8 preserves Unicode scalar order,
/// and folding ASCII letters leaves multibyte characters untouched.
pub(super) fn compare_names(left: &str, right: &str) -> Ordering {
    let (mut a, mut b) = (left.as_bytes(), right.as_bytes());
    while let (Some((&x, xs)), Some((&y, ys))) = (a.split_first(), b.split_first()) {
        let order = if x.is_ascii_digit() && y.is_ascii_digit() {
            let (n, rest_a) = number(a);
            let (m, rest_b) = number(b);
            (a, b) = (rest_a, rest_b);
            n.len().cmp(&m.len()).then_with(|| n.cmp(m))
        } else {
            (a, b) = (xs, ys);
            x.to_ascii_lowercase().cmp(&y.to_ascii_lowercase())
        };
        if order != Ordering::Equal {
            return order;
        }
    }
    a.len().cmp(&b.len())
}

// Compare significant digits directly so even very long runs cannot overflow.
fn number(input: &[u8]) -> (&[u8], &[u8]) {
    let len = input.iter().take_while(|b| b.is_ascii_digit()).count();
    let (digits, rest) = input.split_at(len);
    let zeros = digits.iter().take_while(|&&b| b == b'0').count();
    (&digits[zeros..], rest)
}
